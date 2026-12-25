# Device management

## In the app and Headquarters
1. App: Settings → Account & Sync → server address → Sign in. The device registers (model, Android version, API, app version).
2. Optional: turn on **Allow device management** (off by default).
3. Headquarters → Devices: send `show_message`, `send_diagnostics`, `sync_library`, `refresh_widgets` or `backup_settings` to your own devices.
4. App: **Check for requests**, then approve (tap) or decline (long press). There is no push; the device polls only when you ask.

Scope: the owner's own devices only. Other users' devices appear as inventory with no diagnostics. Every action is audited. Turning the switch off or removing the device revokes access. This path has been API tested, not run from a physical phone.

## ADB (computer or Termux)
`android/tools/cadence-adb.sh`: devices, pair, connect, info, install, logs, crash, screenshot, tiles, uninstall, revoke. Confirmation for install and uninstall; a local log in `~/.cadence-adb-audit.log`. Not tested against a device here.

| Operation | Needs |
|---|---|
| USB | Developer options, USB debugging, accept the RSA prompt |
| Wireless | Android 11+, same network, pairing code |
| Logs of a release build | ADB authorization |

ADB from the web console is not implemented. Nothing bypasses device locks, consent or Android security.
