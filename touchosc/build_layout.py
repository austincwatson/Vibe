#!/usr/bin/env python3
"""
Builds PedalSystem.tosc (TouchOSC, current version) for iPhone portrait.

    python3 build_layout.py

A .tosc file is zlib-compressed XML (<lexml version="3">). The layout is
generated here; all behaviour lives in pedal_system.lua (the root script).
"""
import os
import uuid
import zlib
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
W, H = 402, 874          # iPhone 17 Pro portrait, points

def hexc(h, a=1.0):
    return (int(h[0:2], 16) / 255, int(h[2:4], 16) / 255, int(h[4:6], 16) / 255, a)

PAPER = hexc("ECE9E2")
PANEL = hexc("F7F5F0")
INK = hexc("151515")
MUTED = hexc("8C8880")
RULE = hexc("151515", 0.16)
SIGNAL = hexc("FF4F12")
CLEAR = (0, 0, 0, 0)

BUTTON_SCRIPT = (
    "function onValueChanged(key)\n"
    "  if key == 'x' and self.values.x == 1 then root:notify('press', self.name) end\n"
    "end\n"
)

def num(v):
    return str(int(v)) if float(v).is_integer() else f"{v:.4f}".rstrip("0").rstrip(".")

def add_prop(props, t, key, value):
    p = ET.SubElement(props, "property", {"type": t})
    ET.SubElement(p, "key").text = key
    v = ET.SubElement(p, "value")
    if t == "r":
        for k, x in zip("xywh", value):
            ET.SubElement(v, k).text = num(x)
    elif t == "c":
        for k, x in zip("rgba", value):
            ET.SubElement(v, k).text = num(round(x, 4))
    elif t == "b":
        v.text = "1" if value else "0"
    elif t == "f":
        v.text = num(value)
    else:
        v.text = str(value)

def make_node(ctype, name, frame, color=CLEAR, *, background=True, outline=False,
              interactive=True, corner=0.0, script="", extra=(), values=(), children=None,
              tag=""):
    n = ET.Element("node", {"ID": str(uuid.uuid4()), "type": ctype})
    props = ET.SubElement(n, "properties")
    add_prop(props, "s", "name", name)
    add_prop(props, "s", "tag", tag)
    add_prop(props, "s", "script", script)
    add_prop(props, "r", "frame", frame)
    add_prop(props, "c", "color", color)
    add_prop(props, "b", "locked", False)
    add_prop(props, "b", "visible", True)
    add_prop(props, "b", "interactive", interactive)
    add_prop(props, "b", "background", background)
    add_prop(props, "b", "outline", outline)
    add_prop(props, "i", "outlineStyle", 0)
    add_prop(props, "b", "grabFocus", ctype not in ("GROUP",))
    add_prop(props, "i", "pointerPriority", 0)
    add_prop(props, "f", "cornerRadius", corner)
    add_prop(props, "i", "orientation", 0)
    for t, k, v in extra:
        add_prop(props, t, k, v)
    vals = ET.SubElement(n, "values")
    for key, default in values:
        v = ET.SubElement(vals, "value")
        ET.SubElement(v, "key").text = key
        ET.SubElement(v, "locked").text = "0"
        ET.SubElement(v, "lockedDefaultCurrent").text = "0"
        ET.SubElement(v, "default").text = default
        ET.SubElement(v, "defaultPull").text = "0"
    ET.SubElement(n, "messages")
    if children is not None:
        ch = ET.SubElement(n, "children")
        for c in children:
            ch.append(c)
    return n

# ---------- primitives ----------
def group(name, frame, children, color=CLEAR, background=False):
    return make_node("GROUP", name, frame, color, background=background, children=children)

def box(name, frame, color, outline=False, corner=0.0):
    return make_node("BOX", name, frame, color, outline=outline, interactive=False,
                     corner=corner, extra=[("i", "shape", 0)])

def rule(name, x, y, w):
    return box(name, (x, y, w, 1), RULE)

def label(name, frame, text="", size=12, color=INK, align=2, mono=True, bg=None,
          outline=False, static=True):
    script = f"function init() self.values.text = [[{text}]] end\n" if (static and text) else ""
    return make_node(
        "LABEL", name, frame, bg or CLEAR, background=bg is not None, outline=outline,
        interactive=False, corner=1.0 if bg else 0.0, script=script,
        extra=[("i", "font", 1 if mono else 0), ("i", "textSize", size),
               ("c", "textColor", color), ("i", "textAlignH", align),
               ("i", "textLength", 0), ("b", "textClip", True)],
        values=[("text", text)],
    )

def button(name, frame, color=hexc("151515", 0.22)):
    return make_node("BUTTON", name, frame, color, background=True, outline=False,
                     script=BUTTON_SCRIPT,
                     extra=[("i", "buttonType", 0), ("b", "press", True),
                            ("b", "release", True), ("b", "valuePosition", False)])

def key(name, x, y, w, h, text, size=12, align=2):
    """A hardware-style key: a filled label (restyled by the script) under a button."""
    return [label(name + "_l", (x, y, w, h), text, size=size, bg=PANEL, outline=True,
                  align=align),
            button(name, (x, y, w, h))]

def caption(name, x, y, w, text, align=1):
    return label(name, (x, y, w, 14), text, size=9, color=MUTED, align=align)

# ---------- header ----------
def header():
    c = []
    c.append(box("logoSq", (16, 54, 10, 10), SIGNAL))
    c.append(label("wordmark", (32, 48, 180, 22), "PEDAL SYSTEM", size=13, align=1))
    c.append(label("model", (150, 48, 60, 22), "PS-1", size=10, color=MUTED, align=1))
    c.append(label("status", (200, 48, 186, 22), "", size=9, color=MUTED, align=3,
                   static=False))
    c.append(rule("rule1", 16, 76, 370))
    c.append(caption("hxCap", 16, 82, 180, "HX STOMP · PRESET / SNAPSHOT"))
    c.append(label("hxReadout", (16, 96, 180, 28), "--- · S-", size=22, align=1,
                   static=False))
    c.append(label("hxReadoutName", (16, 124, 180, 14), "", size=9, color=MUTED, align=1,
                   static=False))
    c.append(box("vrule", (200, 84, 1, 52), RULE))
    c.append(caption("zCap", 210, 82, 176, "ZOIA · PATCH"))
    c.append(label("zoiaReadout", (210, 96, 176, 28), "--", size=22, align=1,
                   static=False))
    c.append(label("zoiaReadoutName", (210, 124, 176, 14), "", size=9, color=MUTED,
                   align=1, static=False))
    c.append(rule("rule2", 16, 142, 370))
    return c

# ---------- SCENES page (frame y=150, h=640) ----------
def scenes_page():
    c = []
    c.append(caption("bankCap", 16, 9, 60, "BANK"))
    for k in range(4):
        c += key(f"bank{k+1}", 64 + k * 54, 0, 50, 32, "ABCD"[k])
    c.append(caption("perfCap", 286, 9, 100, "PERFORM", align=3))

    tw, th, gap = 181, 112, 8
    for t in range(8):
        col, row = t % 2, t // 2
        x, y = 16 + col * (tw + gap), 42 + row * (th + gap)
        p = f"tile{t+1}"
        c.append(group(p, (x, y, tw, th), [
            box(p + "_bg", (0, 0, tw, th), PANEL, outline=True, corner=1.0),
            box(p + "_sw", (12, 12, 10, 10), SIGNAL),
            label(p + "_num", (28, 6, 60, 22), f"{t+1:02d}", size=11, color=MUTED, align=1,
                  static=False),
            label(p + "_state", (tw - 80, 6, 68, 22), "", size=9, color=SIGNAL, align=3,
                  static=False),
            label(p + "_name", (12, 34, tw - 24, 40), "", size=20, align=1, mono=False,
                  static=False),
            label(p + "_info", (12, 80, tw - 24, 22), "", size=9, color=MUTED, align=1,
                  static=False),
            button(f"scene{t+1}", (0, 0, tw, th), color=hexc("FF4F12", 0.30)),
        ]))

    y = 42 + 4 * (th + gap) + 4         # 526
    c.append(rule("qRule", 16, y - 6, 370))
    c += key("qTuner", 16, y, 86, 46, "TUNER", size=11)
    c += key("qTap", 106, y, 86, 46, "TAP", size=11)
    for k in range(3):
        c += key(f"qS{k+1}", 196 + k * 65, y, 60, 46, f"S{k+1}", size=13)
    y2 = y + 52
    c.append(caption("qZCap", 16, y2 + 16, 50, "ZOIA"))
    c += key("qZdown", 64, y2, 70, 46, "−", size=18)
    c.append(label("qZ", (138, y2, 116, 46), "Z --", size=16, static=False))
    c += key("qZup", 258, y2, 70, 46, "+", size=18)
    c += key("qByp", 332, y2, 54, 46, "BYP", size=10)
    return c

# ---------- DEVICES page ----------
def devices_page():
    c = []
    c.append(label("devHxTitle", (16, 0, 370, 14), "HX STOMP", size=9, color=MUTED, align=1,
                   static=False))
    c += key("devM10", 16, 20, 52, 52, "−10", size=11)
    c += key("devM1", 72, 20, 52, 52, "−1", size=13)
    c.append(label("devHx", (128, 18, 146, 40), "001", size=32, static=False))
    c.append(label("devHxName", (128, 56, 146, 16), "", size=9, color=MUTED, static=False))
    c += key("devP1", 278, 20, 52, 52, "+1", size=13)
    c += key("devP10", 334, 20, 52, 52, "+10", size=11)
    c += key("devLoad", 16, 78, 370, 40, "LOAD PRESET", size=12)
    for k in range(3):
        c += key(f"dS{k+1}", 16 + k * 126, 124, 118, 48, f"SNAPSHOT {k+1}", size=11)
    c += key("dTap", 16, 178, 183, 40, "TAP TEMPO", size=11)
    c += key("dTuner", 203, 178, 183, 40, "TUNER", size=11)

    c.append(rule("devRule", 16, 228, 370))
    c.append(label("devZTitle", (16, 234, 370, 14), "ZOIA", size=9, color=MUTED, align=1,
                   static=False))
    cw, chh, gy = 43, 30, 4
    gx = (370 - 8 * cw) / 7
    for p in range(64):
        col, row = p % 8, p // 8
        c += key(f"zp{p}", 16 + col * (cw + gx), 254 + row * (chh + gy), cw, chh,
                 f"{p:02d}", size=11)
    y = 254 + 8 * (chh + gy) + 2        # 528
    c += key("dZOn", 16, y, 183, 40, "ZOIA ENGAGE", size=11)
    c += key("dZOff", 203, y, 183, 40, "ZOIA BYPASS", size=11)
    c.append(caption("monCap", 16, y + 46, 200, "MIDI MONITOR"))
    for i in range(5):
        c.append(label(f"mon{i+1}", (16, y + 60 + i * 11, 370, 11), "", size=8,
                       color=INK if i == 0 else MUTED, align=1, static=False))
    return c

# ---------- EDIT page (combination builder) ----------
def edit_page():
    c = []
    c.append(caption("eTitle", 16, 0, 370, "COMBINATION BUILDER"))
    cols = (("Hx", 16, "A · HX STOMP"), ("Z", 205, "B · ZOIA"))
    for tag, x, title in cols:
        c.append(caption(f"b{tag}Cap", x, 18, 181, title))
        c.append(label(f"b{tag}", (x, 32, 181, 40), "", size=32, align=1, static=False))
        c.append(label(f"b{tag}Name", (x, 72, 181, 14), "", size=9, color=MUTED, align=1,
                       static=False))
        for i, (suffix, text) in enumerate((("M10", "−10"), ("M1", "−1"),
                                            ("P1", "+1"), ("P10", "+10"))):
            c += key(f"b{tag}{suffix}", x + i * 46, 92, 43, 42, text, size=11)
    # HX snapshot row
    c.append(caption("bSCap", 16, 140, 181, "SNAPSHOT"))
    for i, text in enumerate(("—", "1", "2", "3")):
        c += key(f"bS{i}", 16 + i * 46, 154, 43, 40, text, size=12)
    c += key("bHxKeep", 16, 200, 181, 34, "KEEP PRESET", size=10)
    # ZOIA side
    c.append(caption("bOptCap", 205, 140, 181, "OPTIONS"))
    c += key("bZKeep", 205, 154, 181, 40, "KEEP PATCH", size=10)
    c += key("bColor", 205, 200, 181, 34, "COLOUR", size=10)
    c.append(box("bColor_sw", (215, 212, 10, 10), SIGNAL))

    c.append(rule("eRule1", 16, 242, 370))
    c += key("bAudition", 16, 250, 181, 48, "AUDITION", size=12)
    c += key("bSave", 205, 250, 181, 48, "SAVE COMBINATION", size=11)
    c.append(label("bHint", (16, 302, 370, 16), "", size=9, color=SIGNAL, align=1,
                   static=False))

    c.append(caption("slotCap", 16, 330, 60, "SLOTS"))
    for k in range(4):
        c += key(f"ebank{k+1}", 64 + k * 54, 322, 50, 30, "ABCD"[k])
    sw, sh = 89, 58
    for t in range(8):
        col, row = t % 4, t // 4
        x, y = 16 + col * (sw + 4), 358 + row * (sh + 4)
        c.append(label(f"slot{t+1}_l", (x, y, sw, sh), "", size=9, bg=PANEL, outline=True,
                       align=1, static=False))
        c.append(box(f"slot{t+1}_sw", (x + 6, y + 6, 8, 8), SIGNAL))
        c.append(button(f"slot{t+1}", (x, y, sw, sh)))
    y = 358 + 2 * (sh + 4) + 4          # 486
    c += key("bCurrent", 16, y, 120, 40, "FROM CURRENT", size=10)
    c += key("bClear", 141, y, 120, 40, "CLEAR SLOT", size=10)
    c += key("bUndo", 266, y, 120, 40, "UNDO", size=10)
    c.append(label("bExtras", (16, y + 46, 370, 14), "", size=8, color=MUTED, align=1,
                   static=False))
    c.append(caption("eNote1", 16, y + 66, 370,
                     "TAP A SLOT TO LOAD IT · SAVE THEN TAP A SLOT TO STORE"))
    c.append(caption("eNote2", 16, y + 80, 370,
                     "SAVE THE DOCUMENT IN THE EDITOR TO KEEP STORED SCENES"))
    return c

# ---------- nav ----------
def nav():
    c = [rule("navRule", 0, 800, W)]
    for i, (name, text) in enumerate((("navDevices", "01  DEVICES"),
                                      ("navScenes", "02  SCENES"),
                                      ("navEdit", "03  EDIT"))):
        x = i * 134
        c.append(box(name + "_ind", (x + 16, 801, 102, 3), SIGNAL))
        c.append(label(name + "_l", (x, 804, 134, 46), text, size=11, color=MUTED))
        c.append(button(name, (x, 801, 134, 52), color=hexc("151515", 0.10)))
    return c

def build():
    with open(os.path.join(HERE, "pedal_system.lua"), encoding="utf-8") as f:
        root_script = f.read()
    children = header() + [
        group("pageScenes", (0, 150, W, 645), scenes_page()),
        group("pageDevices", (0, 150, W, 645), devices_page()),
        group("pageEdit", (0, 150, W, 645), edit_page()),
    ] + nav()
    root_node = make_node("GROUP", "root", (0, 0, W, H), PAPER, background=True,
                          script=root_script, children=children)
    lexml = ET.Element("lexml", {"version": "3"})
    lexml.append(root_node)
    xml = ET.tostring(lexml, encoding="UTF-8", xml_declaration=True)
    out = os.path.join(HERE, "PedalSystem.tosc")
    with open(out, "wb") as f:
        f.write(zlib.compress(xml, 9))
    return out, xml

if __name__ == "__main__":
    path, xml = build()
    print(f"wrote {path} ({os.path.getsize(path)} bytes, {xml.count(b'<node ')} controls)")
