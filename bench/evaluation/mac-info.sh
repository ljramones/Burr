#!/bin/sh
# Capture only public machine characteristics. Never run a workload.
set -eu
if [ "$(uname -s)" != Darwin ] || [ "$(uname -m)" != arm64 ]; then
    echo "Use a native arm64 shell on Larry's Mac." >&2
    exit 2
fi
cpu=$(sysctl -n machdep.cpu.brand_string)
case "$cpu" in
    *"M4 Max"*) ;;
    *) printf 'Expected the M4 Max, observed %s\n' "$cpu" >&2; exit 2 ;;
esac
printf 'captured_utc=%s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
printf 'chip=%s\narch=arm64\n' "$cpu"
printf 'macos=%s\nbuild=%s\n' "$(sw_vers -productVersion)" "$(sw_vers -buildVersion)"
for key in hw.memsize hw.physicalcpu hw.logicalcpu hw.perflevel0.physicalcpu hw.perflevel1.physicalcpu; do
    value=$(sysctl -n "$key" 2>/dev/null || echo unavailable)
    printf '%s=%s\n' "$key" "$value"
done
printf '%s\n' 'Check the JDK, power mode, shared timing lock and explicit timing authorization separately.'
