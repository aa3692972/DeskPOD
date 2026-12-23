# DeskPod v0.9 UI update (from DeskPod_UI_mockup.html)

New files (deskpod-android-lib/src/main)
- java/.../main/DeskPodHome.java        Home, New computer and Settings screens (logic)
- java/.../main/DeskPodBootActivity.java Boot prompt, Boot menu, No boot disk (landscape)
- java/.../main/DeskPodPill.java        Floating toolbar of a running computer
- java/.../main/DpLogoView.java, DpSpinnerView.java   Logo and boot spinner, drawn in code
- res/layout/dp_*.xml, res/drawable/dp_*.xml, ic_*.xml, res/animator/dp_press_scale.xml

Changed
- res/values/colors.xml, styles.xml      mockup palette (the old settings page picks it up too)
- res/drawable-*/deskpod.png             app icon redrawn as the mockup logo
- DeskPodActivity.java                   installs the new screens; the old page is "Advanced settings"
- DeskPodSDLActivity.java                floating toolbar; DeskPodSplash.java restyled
- MachineController.java                 readStoredMachine() for the list
- AndroidManifest.xml (lib)              DeskPodBootActivity
- DeskPodEmuActivity.java (x86)          Security button opens Security and backup

Not compiled here (no Android SDK). Build with the usual GitHub workflow and test on a phone.

## Gaps filled (not compiled)
Rename/export/delete on long press, ISO row, Drives screen, new Settings and Advanced screens, new "please wait" sheet.

## Finishing pass (not compiled)
- Control panel: added "One to one" and "Stretch" (Screen group) and a separate "Center mouse" id; panel tiles now have icons (ic_keyboard, ic_mouse, ic_disc, ic_disk, ic_pause, ic_power, ic_sliders).
- Home long press: "Export this computer" now exports only that computer (MachineExporter.promptExport(activity, name), MachineOpenHelper.exportMachines(name)).
- Encrypt/Decrypt progress in DeskPodEmuActivity uses the DeskPod "please wait" sheet (no more ProgressDialog).
- Removed unused drawables dp_go_ghost.xml and dp_pod.xml. Added res/values/ids.xml.
- Offline checks run: all XML well-formed, Java syntax parses, every R.* / @resource name exists (apart from Android's own).

## Still open
- Old Advanced settings page is hidden but still performs the saving (rewrite of DeskPodActivity pending).
- New screens contain English-only text (ja/ko/zh fall back to English).
- Launch screen redraw and large-font / rotation checks need a device.

## Logo screen like a PC (banner + ring) is in DeskPodSplash.java

## Boot screens like a real PC + landscape on start (not compiled)
- DeskPodBootActivity + dp_boot.xml rewritten: BIOS power-on screen (logo, CPU, memory test counting up, drives found), "Press DEL / F12", auto boot after the screen, classic "No bootable device" and "Reboot and Select proper Boot device" messages (any key / tap), blue boot-device menu (Up/Down, Enter, Esc, tap). Fixed a duplicate onKeyDown that would have broken the build.
- New setting "Landscape when a computer starts" (default on): DeskPodSDLActivity is sensorLandscape in the manifest and ScreenUtils uses it for the automatic orientation. New "Rotate" tile in the control panel.

## Running-computer panel and OS logos (not compiled)
- DeskPodPill: floating button is now an icon; the panel has a header (computer name + green "Running" chip) and icon tiles (4 columns portrait, 6 landscape). Shut down is red.
- New vector icons res/drawable/icn_*.xml (27). New OS logo tiles res/drawable/os_*.xml (14) are picked up by DpOs automatically. They are drawn approximations, not the official files.
- Removed unused ic_* icons that the new set replaces.

## Running panel redo, OS logos, logo build fix (not compiled)
- Running-computer panel (DeskPodPill.panel): header now has the system logo (same DpOs as Home), name, "Disc: <iso>" line and a Running/Paused chip. Four big buttons (Keyboard, Mouse, Pause, Shut down - red). Everything else sits in four groups (Input, Screen, Computer, Info) that open when tapped. No two tiles share an icon (new icn_mouse_ext, icn_keycap, icn_rotate). New dp_btn_accent_soft, dp_btn_danger_soft, color dpDangerSoft.
- OS logos (os_*.xml): redrawn in each system's own colours and shape on a light tile (Windows 11/10 panes, XP and 7 wavy flag, Ubuntu circle of friends, Debian swirl, Fedora, Arch, Mint, Alpine, Lubuntu). They are still drawings, not the official files. antiX, Puppy and Tiny Core are simple symbols.
- Official logos: put PNGs in icons/ (see icons/README.txt). The workflow now deletes the matching drawn logo and copies the PNG to drawable-nodpi, so the real one shows on every phone (before, only xxhdpi phones got it).
- Checked offline: all XML well-formed, every R.drawable/R.id/R.color used by the panel exists, brackets balance. Needs the GitHub build and a phone test.

## Real logos at build time, look polish (not compiled)
- Workflow: now downloads real logos from Simple Icons (jsDelivr) for each system, turns them into 192px PNGs on a light rounded tile (rsvg-convert + ImageMagick) and uses them instead of the drawn ones. A logo that cannot be downloaded keeps the drawn version; the build log says which. PNGs in icons/ override. (The tool that made this zip has no internet, so the download itself is untested.)
- Look: cards have a soft shadow and thin border (dp_card), buttons a blue gradient (dp_button), the computer preview box a dark gradient (dp_preview).

## Real logo artwork embedded (not compiled)
- os_debian, os_arch, os_alpine, os_lubuntu (Simple Icons) and os_ubuntu, os_fedora, os_win10 (Font Awesome Free) are now the real brand artwork, converted to vector drawables on a light tile, in each brand's colour. See icons/LOGO-SOURCES.txt.
- Still drawn by hand: Windows 11/7/XP, Linux Mint, Puppy, Tiny Core, antiX. The GitHub build still tries to download real versions of those (Mint is on Simple Icons) and uses them if it can.
- Arc flags in the pasted paths were rewritten with spaces so older Android versions read them correctly.

## Windows versions
- Real artwork: Windows 11 (four squares) and Windows XP (four coloured panes) from Simple Icons; Windows 10 from Font Awesome.
- DpOs now recognises more Windows names: Vista (uses the 7 orb), 8 / 8.1 (flat flag, same as 10), 2000 / ME / 98 / 95 / NT / Server 2003 (XP flag), and plain "windows" (flat flag).
- Windows 7 and Vista are still my drawing (no free copy of their logo was reachable).

## No CD or floppy wording anywhere you can see (not compiled)
- Floppy is off (Config.enableEmulatedFloppy = false): no floppy rows or boot choice; the Drives dialog hides them too.
- The disc is called "Boot disc (ISO)" everywhere: drive settings, boot screen, summary lines. Boot choices read "Automatic", "Boot disc (ISO)", "Hard drive" (saved values are unchanged, so existing computers keep working).
- Settings summary uses "Drive 1-4" instead of HDA-HDD and "Boot disc" instead of CDROM.
- Inside the engine the disc is still a virtual CD-ROM (needed by the emulator); that never shows on screen.

## Build fixes
- DeskPodSDLActivity: mSurface's class (SDLSurface) is package-private in the SDL library, so calling getWidth/getHeight/setScaleX/setScaleY/getParent on it directly failed to compile (16 errors in the GitHub build). All such calls now go through dpSurface(), which returns it as a plain View.
- DeskPodHome: `running` is now final so the Start button handler can read it (the GitHub build failed on this).
