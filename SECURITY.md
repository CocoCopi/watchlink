# Security policy

## Supported versions

Only the latest release receives security fixes.

## Reporting a vulnerability

Please do not open a public issue for a security problem. Use GitHub's private
vulnerability reporting on this repository, or contact the maintainer through
the GitHub profile linked in the repository metadata.

Include:

- A description of the issue and its impact
- Steps to reproduce or a proof of concept
- Affected Android versions and device models, when relevant

You can expect an initial response within seven days. Please allow time for a
fix before public disclosure.

## Scope

WatchLink handles Bluetooth LE data locally. It declares no internet permission
and stores nothing on disk. Reports about permission handling, GATT state
management, exported components, or dependency vulnerabilities are in scope.

Reports asking for help bypassing Apple activation locks are out of scope.
