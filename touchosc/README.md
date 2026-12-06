# PEDAL SYSTEM — TouchOSC layout

A TouchOSC control surface for the iPhone (portrait). It switches the **Line 6 HX Stomp** and **Empress ZOIA** together, one scene per button.

```
iPhone (TouchOSC) ──USB-C──▶ HX Stomp ──MIDI OUT/THRU (5-pin)──▶ ZOIA
```

| File | What it is |
|---|---|
| `PedalSystem.tosc` | The layout. Open this in TouchOSC. |
| `pedal_system.lua` | The root script: scenes, timing, MIDI and config. It's already inside the `.tosc`; this copy is for reading and editing. |
| `build_layout.py` | Rebuilds `PedalSystem.tosc` from the script: `python3 build_layout.py` |

---

## 1. Hardware

1. **Cable:** connect the iPhone (USB-C) to the HX Stomp's **USB-B** port with a USB-C to USB-B cable. The HX Stomp has its own power supply, so the phone only carries data.
2. **5-pin MIDI:** run a cable from the HX Stomp's **MIDI OUT/THRU** to the **ZOIA's MIDI IN**. The ZOIA uses a TRS MIDI jack, so you need the right TRS-to-DIN adapter for it.
3. **Audio warning:** when the phone is plugged in, iOS may send its own audio (notifications, ringtones) to the HX Stomp's USB audio. Use Focus or Do Not Disturb, or mute the phone, at gigs.

## 2. HX Stomp settings

On the HX Stomp, go to **Global Settings → MIDI/Tempo**. Menu names can differ slightly between firmware versions.

| Setting | Value | Why |
|---|---|---|
| MIDI Base Channel | **1** | Matches `HX_CH` in the script |
| MIDI Over USB | **On** | Lets the HX Stomp receive MIDI from the phone |
| MIDI Thru | **On** | Copies incoming MIDI to the 5-pin MIDI OUT, which is how ZOIA messages get through |
| MIDI PC Send | **On** (recommended) | The HX Stomp reports preset changes made on its own footswitches back to the phone, so the display stays correct |

## 3. ZOIA settings

Press **Shift + Config** and set the **MIDI channel to 2** (this matches `ZOIA_CH`).

**The two channels must be different.** If the HX Stomp and the ZOIA share a channel, the HX Stomp would also act on every ZOIA patch change, and the ZOIA would also act on every HX Stomp preset change.

## 4. TouchOSC

1. Put `PedalSystem.tosc` on the phone (AirDrop, Files, or iCloud Drive) and open it in TouchOSC.
2. In TouchOSC, go to **Connections → MIDI → Connection 1**: set **Send port** and **Receive port** to **HX Stomp**. The script only sends on Connection 1.
3. Switch to control mode (▶). Tap **03 EDIT → AUDITION**. The HX Stomp should change preset and the MIDI monitor on **01 DEVICES** should show `TX …`.

## 5. Verify the ZOIA bridge (do this once)

Line 6 documents that **MIDI Thru forwards messages arriving at MIDI IN *or USB MIDI IN*** to the 5-pin output. However, some HX Stomp owners report that USB CCs didn't pass through. Test it on your firmware:

1. Go to **01 DEVICES** and tap two different ZOIA patch numbers, e.g. `03`, then `05`.
2. **If the ZOIA changes patch:** the bridge works, and everything in this layout works as designed.
3. **If the ZOIA doesn't change:**
   - Check that MIDI Thru is on, the cable goes to the HX Stomp's **OUT/THRU**, the ZOIA is on channel 2, and the TRS adapter type is right.
   - Update the HX Stomp firmware.
   - If it still fails, use the **Command Center fallback** below.

### Command Center fallback (only if Thru doesn't pass USB MIDI)

The HX Stomp can create the ZOIA message itself. For each HX preset you use:

1. Open **Command Center** and choose an **Instant** command (⚡).
2. Set it to **Program Change**, **MIDI channel 2**, and the ZOIA patch number.
3. Per forum reports (not an official Line 6 source), the Instant command's value can differ per snapshot. Choose a snapshot, change the PC value, and **save** the preset.
4. In the Global settings, the **Duplicate PC** option decides whether the same PC is sent again when you switch snapshots.

The phone then only sends HX preset and snapshot messages, and the HX Stomp changes the ZOIA. In this mode the ZOIA patch a scene sends is ignored, because it never reaches the ZOIA.

---

## Using it

### 02 SCENES: performing
- **8 large scene buttons per bank, 4 banks (A–D) = 32 scenes.** A scene fires the moment you touch it. The active scene is shown inverted (black).
- Each button shows the scene number, name, and colour, plus `HX 001·S2   Z 04` (`KEEP` means that device is left alone).
- **Quick strip:**
  - **TUNER** toggles the HX tuner (CC68).
  - **TAP** is tap tempo (CC64).
  - **S1–S3** pick HX snapshots (CC69).
  - **ZOIA − / +** step through ZOIA patches.
  - **BYP** toggles the ZOIA between engaged and bypassed (CC60).
- The header always shows the current HX preset · snapshot and ZOIA patch.

### 01 DEVICES: direct control
- **HX:** step to a preset with −10/−1/+1/+10, then tap **LOAD PRESET**. Below that are Snapshot 1–3, Tap Tempo, and Tuner.
- **ZOIA:** a grid of all 64 patches. Tap one to load it. Below that are Engage and Bypass.
- **MIDI monitor:** the last 5 messages sent (`TX`) or received (`RX`), shown as raw bytes.

### 03 EDIT: combination builder
1. **A · HX STOMP:** pick a preset (−10/−1/+1/+10) and a snapshot (`—` means don't send a snapshot). **KEEP PRESET** leaves the HX preset alone and only sends the snapshot.
2. **B · ZOIA:** pick a patch. **KEEP PATCH** leaves the ZOIA alone.
3. **AUDITION** sends the combination now without saving it.
4. **SAVE COMBINATION**, then tap a slot. Choosing the slot is the second step: nothing is overwritten until you pick one. Tap SAVE again to cancel.
5. **Other controls:**
   - **UNDO** restores the last slot you overwrote or cleared.
   - **Tap a slot** (without SAVE) to load that scene into the builder. Change one side, then save it to another slot. For example, the same HX preset paired with a different ZOIA patch for the next song.
   - **FROM CURRENT** loads whatever the rig is on now.
   - **CLEAR SLOT**, then tap a slot, deletes a scene.
   - **COLOUR** cycles the colour for the next scene you store.

Stored scenes are named automatically from your preset and patch names, e.g. `PLEXI / SHIMMER`. To name them, fill in `HX_NAMES` and `ZOIA_NAMES` at the top of the script (see below).

> **Keeping your changes:** scenes are kept in the document's root `tag`. After a programming session, switch to TouchOSC's **editor and save the document**. Otherwise TouchOSC may reload the old version next time. Keep a copy of the `.tosc` as a backup.

### What a scene sends, in order

| Step | Message | Then waits |
|---|---|---|
| HX preset | PC *n*, ch 1, skipped if that preset is already loaded | 150 ms, while the HX Stomp loads the preset |
| HX snapshot | CC69 = 0/1/2, ch 1 | 20 ms |
| ZOIA patch | PC *n*, ch 2, forwarded by the HX Stomp's MIDI Thru | 120 ms |
| Extras | any extra CC/PC messages | 20 ms each |

Tapping another scene while one is still sending cancels whatever hasn't gone out yet.

Skipping the preset when it's already loaded means moving from CLEAN (preset 1, snapshot 1) to BUILD (preset 1, snapshot 2) sends only a snapshot change. Reloading the preset would cut delay and reverb tails.

---

## Editing the script (names, demo scenes, channels, timing)

In TouchOSC's editor, select the **root** of the document, then open **Script**. Everything you'd change is in the **CONFIG** block at the top:

- `HX_CH`, `ZOIA_CH`: MIDI channels
- `HX_NAMES = { [4] = "PLEXI" }`, `ZOIA_NAMES = { [11] = "SHIMMER" }`: names for presets and patches
- `HX_SETTLE_MS`, `ZOIA_SETTLE_MS`, `GAP_MS`: timing between messages. Raise `HX_SETTLE_MS` if a snapshot is sometimes missed after a preset change.
- `SKIP_SAME_PRESET`: set to `false` to always resend the HX preset.
- `DEFAULT_SCENES`: the starting scenes. Each can have extra messages: `x = "2:CC60=127;1:CC1=64"` (`channel:CCnumber=value` or `channel:PCprogram`). Extras are also kept when you load a scene into the builder and save it again.

After editing, you can also rebuild the file on a computer: edit `pedal_system.lua`, then run `python3 build_layout.py`.

## MIDI reference

**HX Stomp** (channel 1, over USB)

| Function | Message |
|---|---|
| Preset 000–125 | Program Change 0–125 |
| Snapshot 1 / 2 / 3 | CC69 value 0 / 1 / 2 |
| Tap tempo | CC64 (127) |
| Tuner | CC68 |
| Footswitch emulation (not mapped in this layout) | CC49–53 |

**ZOIA** (channel 2, via the HX Stomp's Thru)

| Function | Message |
|---|---|
| Patch slot 0–63 | Program Change 0–63 |
| Engage / bypass | CC60, 127 = engaged, 0 = bypassed |

CCs you assign to MIDI CC In modules inside a ZOIA patch can be sent as scene extras.

Check these against your firmware's manual. Every number above is a constant at the top of the script, so a wrong one is a one-line fix.

## Limits

- TouchOSC doesn't tell a script whether a MIDI message was delivered. **`TX` in the monitor means TouchOSC was asked to send it to Connection 1.** If the HX Stomp isn't connected, nothing arrives and nothing is reported.
- The ZOIA can't send anything back through this chain, so the ZOIA patch shown is the last one sent, not one the ZOIA confirmed.
- TouchOSC has no on-screen keyboard for controls, so scene names come from the name tables. You can also type one into the root `tag` in the editor: the format is `slot|hx|snap|zoia|colour|name|extras` per line.
