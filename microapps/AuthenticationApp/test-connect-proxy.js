// Local test proxy: CONNECT tunnels only, with an explicit destination allowlist.
const http = require("node:http");
const net = require("node:net");
const os = require("node:os");
const readline = require("node:readline/promises");

class InvalidInputError extends Error {}

function isPrivateIPv4(address) {
  if (net.isIP(address) !== 4) return false;
  const [first, second] = address.split(".").map(Number);
  return first === 10 || (first === 172 && second >= 16 && second <= 31) ||
    (first === 192 && second === 168);
}

function parseDestination(input, allowPath = false) {
  const text = input.trim();
  if (!text || /\s/.test(text)) throw new InvalidInputError("Enter an HTTPS hostname or URL.");
  let url;
  try {
    url = new URL(text.includes("://") ? text : `https://${text}`);
  } catch (error) {
    if (!(error instanceof TypeError)) throw error;
    throw new InvalidInputError("Enter a valid HTTPS hostname or URL.");
  }
  if (url.protocol !== "https:" || url.username || url.password || url.search || url.hash ||
      (!allowPath && url.pathname !== "/")) {
    throw new InvalidInputError("Use HTTPS without credentials, query, fragment, or an extra path.");
  }
  const host = url.hostname.replace(/^\[|\]$/g, "").toLowerCase();
  if (!host) throw new InvalidInputError("A destination hostname is required.");
  const port = url.port ? Number(url.port) : 443;
  if (port < 1) throw new InvalidInputError("The destination port must be between 1 and 65535.");
  return { host, port };
}

function destinationKey({ host, port }) {
  return `${host}:${port}`;
}

function selectLocalAddress(input, interfaces) {
  if (input === "" && interfaces.length === 1) return interfaces[0].address;
  if (!/^[1-9]\d*$/.test(input) || Number(input) > interfaces.length) {
    throw new InvalidInputError("Choose a listed address by number.");
  }
  return interfaces[Number(input) - 1].address;
}

function createProxy(destinations) {
  const allowedDestinations = new Set(destinations.map(destinationKey));
  const server = http.createServer((request, response) => {
    response.writeHead(405, { "Content-Type": "text/plain", "Connection": "close" });
    response.end("HTTPS CONNECT only\n");
  });

  server.on("connect", (request, client, head) => {
    let upstream;
    client.on("error", () => upstream?.destroy());
    client.on("close", () => upstream?.destroy());
    let destination;
    try {
      destination = parseDestination(request.url);
    } catch (error) {
      if (!(error instanceof InvalidInputError)) throw error;
      client.end("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n");
      console.warn("CONNECT rejected: invalid destination.");
      return;
    }
    if (!allowedDestinations.has(destinationKey(destination))) {
      client.end("HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n");
      console.warn("CONNECT rejected: destination is not on the allowlist.");
      return;
    }

    const { host, port } = destination;
    upstream = net.connect({ host, port });
    let connected = false;
    upstream.on("error", (error) => {
      console.error(`${new Date().toISOString()} CONNECT ${host}:${port} failed: ${error.code || "network error"}`);
      if (connected) client.destroy();
      else client.end("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n");
    });
    upstream.on("connect", () => {
      connected = true;
      console.log(`${new Date().toISOString()} CONNECT ${host}:${port}`);
      client.write("HTTP/1.1 200 Connection Established\r\n\r\n");
      if (head.length) upstream.write(head);
      client.pipe(upstream);
      upstream.pipe(client);
    });
  });

  server.on("clientError", (error, socket) => {
    console.warn(`Invalid proxy request: ${error.code || "protocol error"}`);
    if (socket.writable) socket.end("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n");
    else socket.destroy();
  });
  return server;
}

async function askValid(rl, signal, prompt, validate) {
  while (true) {
    const answer = (await rl.question(prompt, { signal })).trim();
    try {
      return validate(answer);
    } catch (error) {
      if (!(error instanceof InvalidInputError)) throw error;
      console.error(`Invalid input: ${error.message}`);
    }
  }
}

async function main() {
  const rl = readline.createInterface({ input: process.stdin, output: process.stdout });
  const abort = new AbortController();
  rl.on("close", () => abort.abort());
  try {
    const localInterfaces = Object.entries(os.networkInterfaces())
      .flatMap(([name, addresses]) => (addresses || [])
        .filter((entry) => !entry.internal && isPrivateIPv4(entry.address))
        .map((entry) => ({ name, address: entry.address })));
    if (localInterfaces.length === 0) {
      throw new Error("No private IPv4 address found on this Mac. Connect to Wi-Fi and retry.");
    }
    console.log(`
============================================================
             AUTHENTICATION TEST PROXY
============================================================
Phone setup:
  - Keep the phone and Mac on the same Wi-Fi; connect the Mac
    to the VPN if needed to reach the portal.
  - Set the phone's manual Wi-Fi proxy to the selected Mac
    Wi-Fi address and proxy port.
  - Trust the portal certificate on the phone if required.
  - Set the portal and an approved OAuth registration in the app.

Authentication app toggles:
  - Use OAuth: CHECKED
  - Auth Tab: UNCHECKED for Custom Tab; CHECKED for Auth Tab
  - Private browsing: UNCHECKED for normal; CHECKED for private
  - Start with Auth Tab and Private browsing UNCHECKED, then
    compare the four browser/private combinations as needed.

This proxy tunnels HTTPS without inspecting it. Any device that
can reach it can use it for the allowed hosts; use a trusted
network. Press Ctrl+C to stop it and remove the phone proxy
after testing. Do not enter credentials into this script.
============================================================`);
    console.log("Detected Mac private IPv4 addresses (check Wi-Fi settings to identify the Wi-Fi address):");
    localInterfaces.forEach(({ name, address }, index) => {
      console.log(`  ${index + 1}. ${address} (${name})`);
    });
    const addressPrompt = localInterfaces.length === 1
      ? "Select the Mac Wi-Fi address [1]: "
      : "Select the Mac Wi-Fi address by number: ";
    const bindAddress = await askValid(rl, abort.signal, addressPrompt, (value) =>
      selectLocalAddress(value, localInterfaces)
    );
    const port = await askValid(rl, abort.signal, "Proxy port [8888]: ", (value) => {
      if (value === "") return 8888;
      const number = Number(value);
      if (!/^\d+$/.test(value) || !Number.isInteger(number) || number < 1 || number > 65535) {
        throw new InvalidInputError("Enter a port from 1 to 65535.");
      }
      return number;
    });
    const portal = await askValid(rl, abort.signal, "Portal HTTPS URL or hostname: ", (value) =>
      parseDestination(value, true)
    );
    const additional = await askValid(
      rl,
      abort.signal,
      "Additional HTTPS hostnames[:port], comma-separated [none]: ",
      (value) => value === "" ? [] : value.split(",").map((host) => parseDestination(host))
    );
    const destinations = [portal, ...additional];
    const server = createProxy(destinations);
    server.on("error", (error) => {
      console.error(`Proxy failed: ${error.code || error.message}`);
      process.exitCode = 1;
    });
    server.listen(port, bindAddress, () => {
      console.log(`Proxy listening on ${bindAddress}:${port}`);
      console.log(`Allowed destinations: ${destinations.map(destinationKey).join(", ")}`);
      console.log("Set the phone's manual Wi-Fi proxy to this Mac address and port.");
      console.log("Set the same portal and an approved OAuth registration in the app; this script does not change the app.");
      console.log("Only listed hosts are reachable through this proxy. Press Ctrl+C to stop, then remove the phone proxy.");
    });
  } finally {
    rl.close();
  }
}

if (require.main === module) {
  main().catch((error) => {
    console.error(`Proxy setup failed: ${error.message}`);
    process.exitCode = 1;
  });
}

module.exports = { createProxy, isPrivateIPv4, parseDestination, selectLocalAddress };
