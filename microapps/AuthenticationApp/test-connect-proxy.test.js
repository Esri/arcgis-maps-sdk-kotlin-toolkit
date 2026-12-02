const assert = require("node:assert/strict");
const net = require("node:net");
const { test } = require("node:test");
const { createProxy, isPrivateIPv4, parseDestination, selectLocalAddress } = require("./test-connect-proxy");

function listen(server) {
  return new Promise((resolve, reject) => {
    server.once("error", reject);
    server.listen(0, "127.0.0.1", () => resolve(server.address().port));
  });
}

function connect(port, authority) {
  return new Promise((resolve, reject) => {
    const socket = net.connect(port, "127.0.0.1");
    let response = "";
    socket.once("error", reject);
    socket.on("connect", () => socket.write(`CONNECT ${authority} HTTP/1.1\r\nHost: ${authority}\r\n\r\n`));
    socket.on("data", function onData(data) {
      response += data.toString();
      if (response.includes("\r\n\r\n")) {
        socket.off("data", onData);
        resolve({ socket, response });
      }
    });
  });
}

test("validates private addresses and HTTPS destinations", () => {
  assert.equal(isPrivateIPv4("192.168.1.12"), true);
  assert.equal(isPrivateIPv4("172.31.0.1"), true);
  assert.equal(isPrivateIPv4("172.32.0.1"), false);
  assert.equal(isPrivateIPv4("127.0.0.1"), false);
  assert.deepEqual(parseDestination("https://Portal.Example:8443/portal", true), {
    host: "portal.example",
    port: 8443,
  });
  assert.deepEqual(parseDestination("idp.example"), { host: "idp.example", port: 443 });
  for (const invalid of ["http://example.com", "https://user:pass@example.com", "example.com/path",
    "https://example.com?token=secret", "example.com:0", ""]) {
    assert.throws(() => parseDestination(invalid));
  }
});

test("selects a detected interface without guessing between multiple addresses", () => {
  const interfaces = [{ address: "192.168.1.2" }, { address: "10.0.0.3" }];
  assert.equal(selectLocalAddress("2", interfaces), "10.0.0.3");
  assert.equal(selectLocalAddress("", interfaces.slice(0, 1)), "192.168.1.2");
  for (const invalid of ["", "0", "3", "1.5"]) {
    assert.throws(() => selectLocalAddress(invalid, interfaces));
  }
});

test("tunnels only allowed hosts and ports", async (t) => {
  const upstream = net.createServer((socket) => socket.on("data", (data) => socket.write(data)));
  const upstreamPort = await listen(upstream);
  t.after(() => upstream.close());
  const secondUpstream = net.createServer((socket) => socket.on("data", (data) => socket.write(data)));
  const secondPort = await listen(secondUpstream);
  t.after(() => secondUpstream.close());
  const proxy = createProxy([
    { host: "127.0.0.1", port: upstreamPort },
    { host: "127.0.0.1", port: secondPort },
  ]);
  const proxyPort = await listen(proxy);
  t.after(() => proxy.close());

  const denied = await connect(proxyPort, "other.example:443");
  assert.match(denied.response, /^HTTP\/1\.1 403 /);
  denied.socket.destroy();
  const wrongPort = await connect(proxyPort, "127.0.0.1:443");
  assert.match(wrongPort.response, /^HTTP\/1\.1 403 /);
  wrongPort.socket.destroy();

  for (const port of [upstreamPort, secondPort]) {
    const allowed = await connect(proxyPort, `127.0.0.1:${port}`);
    assert.match(allowed.response, /^HTTP\/1\.1 200 /);
    const echoed = new Promise((resolve) => allowed.socket.once("data", (data) => resolve(data.toString())));
    allowed.socket.write("test payload");
    assert.equal(await echoed, "test payload");
    allowed.socket.destroy();
  }
});
