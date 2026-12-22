# ByeByeDPI Ultimate — alpha project

A minimal bilingual (Russian/English) Android interface prototype.

## Current status
This archive contains the UI prototype only. It does **not** yet contain a working
DPI engine or Android VPN tunnel. The Start button intentionally does not pretend
to connect. Do not distribute this prototype as a functioning bypass client.

## Principles
- Free, no ads, no account, no paid server requirement.
- Russian and English interface.
- Simple home screen; advanced controls kept separate.
- Local processing where technically possible.
- No analytics or traffic logging.

## Candidate engine
The candidate upstream project is https://github.com/dovecoteescapee/ByeDPIAndroid
(GPL-3.0). Its documentation describes a local ByeDPI proxy with Android VPN
traffic redirection. It also explicitly says this is not an encrypted VPN and
does not hide the user's IP address.

Before integrating/redistributing upstream code:
1. Pin and review a specific upstream commit.
2. Preserve copyright notices and include the GPL-3.0 license.
3. Publish corresponding source for distributed binaries as required by GPL-3.0.
4. Review native dependencies, build scripts, permissions, and supply-chain risks.
5. Show “Connected” only after proxy and tunnel health checks pass.

The native engine has build requirements beyond a simple Compose app (Android
SDK/NDK and CMake may be required). This prototype APK, if built, is not a
working DPI circumvention client.

## YouTube and allowlists
DPI desynchronization may help with some filtering, but cannot guarantee access
through strict allowlists. Networks that permit only explicitly approved
destinations may require an authorized relay/server. No free relay is included
or promised by this project.
