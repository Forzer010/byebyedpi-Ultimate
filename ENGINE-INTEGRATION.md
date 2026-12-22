# Engine integration checklist

- [ ] Select and pin a reviewed ByeDPIAndroid upstream revision.
- [ ] Review GPL-3.0 obligations and preserve notices.
- [ ] Build native submodules with documented NDK/CMake versions.
- [ ] Manage lifecycle in an Android foreground service.
- [ ] Request VPN consent using `VpnService.prepare()`.
- [ ] Start local proxy and TUN-to-SOCKS tunnel; stop both on failure.
- [ ] Report connected only after proxy, TUN, and tunnel health checks pass.
- [ ] Handle stop/revoke and persistent notification controls.
- [ ] Keep diagnostics opt-in and avoid browsing-history collection.
- [ ] Test IPv4/IPv6, DNS, Android 8+, battery restrictions, and restart.
- [ ] Test YouTube/allowlist behavior separately on authorized networks.
