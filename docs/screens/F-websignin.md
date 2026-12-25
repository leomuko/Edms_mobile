# F. feature:websignin

The phone confirms sign-ins to EDMS+ on the web. See the design notes in `../docs/plan/01-app-scope-and-timeline.md`. The whole feature is simulated: `ASSUMPTION(api)` throughout.

**F1 Overview.** Off: what it does in three short steps, "Set up". On: status, this phone, Show offline code, Devices, Backup codes, Recent sign-ins, Turn off (biometric and confirm).
**F2 Set up.** (1) Instruction: on the web open Settings, Security, Set up the EDMS+ app. (2) QR scanner through `core:platform` or "Enter setup code" (demo code `NWH4-7QK2`; anything else fails with a clear message). (3) Biometric confirmation. (4) Backup codes: 8 codes, Copy, Save as file, tick "I've saved these" to finish.
**F3 Sign-in request.** Full screen, also opens from Home and the notification. "Are you trying to sign in?", browser and OS, approximate location, IP, time, countdown ring of 60 s. "Enter the number shown on your computer": two-digit field with large digits and numeric keyboard. Approve is disabled until two digits. Then biometric. Correct number (Demo controls shows it): "You're signed in on the web". Wrong: "That number doesn't match", 2 tries left, then the request is cancelled. "No, it's not me" asks: Just deny, or Deny and report, which advises changing the password and links to it. Expired state with an explanation. No way to approve without the number.
**F4 Offline code.** Real TOTP (RFC 6238, SHA-1, 30 s, 6 digits) from the demo secret, implemented in common code with the RFC test vectors as tests. Large digits "482 913", a countdown ring, Copy (marks the clipboard entry sensitive on Android).
**F5 Devices.** This phone marked, others with last used, Remove (confirm).
**F6 Recent sign-ins.** Approved, denied, reported, expired, with device, place and time.
Screens F2 (codes), F3 and F4 block screenshots in non-demo builds (`SecureScreen` in `core:platform`; off in demo so QA can capture).
