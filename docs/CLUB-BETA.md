# RX Control — XU10 club beta requirements

Status: design requirements, not a release or compatibility certification.

Scope: first-generation Lexus RX 300, all markets and model years as candidates, not as confirmed supported vehicles. Toyota Harrier is outside the initial beta. Do not infer protocol from year or market alone.

## Identification
Collect owner-confirmed year, market, engine and chassis. Keep these separate from observed protocol, supported PID bitmap and optional ECU identifiers. VIN may be unavailable. Never claim exact trim or market based on protocol alone. No automatic fallback across unknown protocols in the initial beta. Existing ISO 9141-2-only transport remains restricted until other profiles are independently validated.

## Safety
Default demo mode. Real connection requires explicit stationary-test consent and a validated profile. Unknown or conflicting identity: disconnect or remain offline. Only standard read-only engine requests from an exact allowlist at the transport boundary; no raw terminal, DTC clearing, active tests, coding, programming, ABS/SRS or body access. Retain session, voltage, pacing and response validation limits. Stop on bus errors, malformed replies, loss of connection or lifecycle exit. No automatic reconnect. Adapter quality and vehicle electrical condition remain external risks.

## Interface
Dark graphite theme, restrained cyan accent, clear Russian labels, accessible contrast, connection and data freshness indicators. Dashboard: vehicle profile and evidence, engine live data, read-only DTC, explanations, local diagnostic report, always-visible STOP. Demo values must be visibly marked and isolated.

## Club release gate
Compile and verify APK signature; run unit and simulated transport tests including invalid responses, cancellation and timeouts; verify exact outgoing commands. Then controlled stationary tests on individually validated profiles. Distribute versioned APK with checksum, changelog, supported-profile list and test instructions. No public vehicle-test release before these gates. Reports local by default, VIN and adapter address omitted from shared logs unless explicitly chosen. No safety guarantee.
