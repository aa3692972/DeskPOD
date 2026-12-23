# DeskPod

Run PC operating systems from an ISO on your Android phone. Built on QEMU (GPL v2, see NOTICE.md).

## Build it (no PC needed)
1. Push this project to a GitHub repo (Termux: git init, add, commit, push).
2. Repo -> Actions -> "Build DeskPod APK" -> Run workflow (1-2 hours).
3. Download the `DeskPod-apk` artifact, unzip, install the APK. (Phone must be 64-bit ARM.)
If the build turns red, copy the error lines. Version/URL mismatches in old libraries are the usual cause.

## Use it
1. Create a new computer. Defaults: 1 GB RAM.
2. (Optional) Hard drive -> create a disk to install the system for good (kept in the private vault).
3. Boot disc -> choose your ISO. Press Start. No hard drive needed: it boots like a USB stick.
4. After installing, set Start from -> Hard Disk.
Mouse: top-bar mouse icon switches Direct touch / Corner touchpad / Full-screen touchpad.

## Security: encrypted machine disks
- When you create a hard drive, "Encrypt this disk" is ticked by default. The disk is then stored encrypted with AES-256-XTS (the standard disk-encryption mode) and is never written to storage as plain data.
- The disk key is random and is protected by a key inside the Android Keystore (secure hardware). The file is unreadable outside DeskPod on this phone.
- How it works: a private in-app disk server (NBD over a private Unix socket) sits between QEMU and the encrypted file, so QEMU sees a normal disk.
- Important: uninstalling DeskPod, clearing its data or resetting the phone destroys the key, and the disks cannot be recovered. Encrypted disks cannot be moved or backed up.
- Not encrypted: ISO files you pick, and the running PC's memory. Saved states/snapshots need an unencrypted (qcow2) disk.
- Extras: optional app lock (phone PIN/fingerprint, off by default); password-protected export/import (AES-256-GCM) for unencrypted disks.

## RAM
New computers start with half of the phone's RAM (at least 1 GB). The RAM list goes up to 16 GB. More RAM does not make emulation faster; CPU speed is the limit.

## Good systems to run (fast on a phone)
Tiny Core, Alpine, antiX, Puppy, Lubuntu/LXQt, Windows XP / 7. Windows 10/11 are very slow under emulation.
Only use Windows with a valid license. Make a trimmed ISO yourself from an official one; unofficial "lite" ISOs from random sites are a malware risk.

## Status
Code complete, not yet compiled or tested on a device. Expect to fix first-build errors.
