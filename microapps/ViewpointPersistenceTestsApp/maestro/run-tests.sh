#!/usr/bin/env bash

set -euo pipefail

if [[ $# -ne 1 || -z "$1" ]]; then
  echo "Usage: $0 <device-id>" >&2
  echo "Use 'adb devices' to find the device ID." >&2
  exit 2
fi

export PATH="${HOME}/.maestro/bin:${PATH}"
if ! command -v maestro >/dev/null 2>&1; then
  echo "Error: Maestro CLI is not installed or is not on PATH." >&2
  exit 1
fi

export MAESTRO_CLI_NO_ANALYTICS=1
export MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

flow_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
output_parent="${flow_dir}/../build/maestro"
mkdir -p "${output_parent}"
output_dir="$(mktemp -d "${output_parent}/all-tests-XXXXXXXX")"

echo "JUnit report: ${output_dir}/results.xml"
echo "Test artifacts: ${output_dir}/artifacts"

exec maestro test --no-ansi --device "$1" \
  --test-output-dir "${output_dir}/artifacts" \
  --format junit \
  --output "${output_dir}/results.xml" \
  "${flow_dir}"
