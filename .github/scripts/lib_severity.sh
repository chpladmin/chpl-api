#!/usr/bin/env bash
# The minimum CVE severity the nightly scan reports and the automated fixes act on (OCD-5609).
# Source this file; do not run it.
#
# CVE_MIN_SEVERITY is CRITICAL, HIGH, MEDIUM or LOW (any case); unset or empty means HIGH. The
# workflow sets it from the repository variable CVE_MIN_SEVERITY, or from the choice made on a
# manual run. The scan, the Teams digest and the automated fixes all read the same value.

# Prints the severities at or above the minimum, most severe first, comma separated
# (HIGH -> CRITICAL,HIGH). Fails, printing nothing, when the minimum is not a known severity.
severities_at_or_above() {
  local minimum
  minimum=$(printf '%s' "${1:-HIGH}" | tr -d '[:space:]' | tr '[:lower:]' '[:upper:]')
  case "${minimum:-HIGH}" in
    CRITICAL) echo "CRITICAL" ;;
    HIGH) echo "CRITICAL,HIGH" ;;
    MEDIUM) echo "CRITICAL,HIGH,MEDIUM" ;;
    LOW) echo "CRITICAL,HIGH,MEDIUM,LOW" ;;
    *) return 1 ;;
  esac
}
