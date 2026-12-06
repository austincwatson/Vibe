--[[
  PEDAL SYSTEM · TouchOSC controller
  iPhone --USB-C--> Line 6 HX Stomp --DIN MIDI OUT (Thru)--> Empress ZOIA

  This is the document (root) script. Every button in the layout just tells
  the root which button was pressed; all MIDI, timing and scene logic lives here.

  ============================================================
  CONFIG: edit these to match your rig
  ============================================================
]]

-- TouchOSC MIDI connection that points at the HX Stomp (Connection 1 = first entry)
local CONN = { true, false, false, false, false }

local HX_CH          = 1    -- HX Stomp MIDI base channel (Global Settings > MIDI/Tempo)
local ZOIA_CH        = 2    -- ZOIA MIDI channel (ZOIA Config menu). MUST differ from HX_CH
local HX_PRESETS     = 126  -- HX Stomp presets 000-125 = Program Change 0-125
local HX_SNAPSHOTS   = 3    -- original HX Stomp: 3 snapshots
local HX_SNAPSHOT_CC = 69   -- CC69 value 0/1/2 = snapshot 1/2/3
local HX_TAP_CC      = 64   -- tap tempo
local HX_TUNER_CC    = 68   -- tuner screen on/off
local ZOIA_PATCHES   = 64   -- ZOIA patch slots 0-63 = Program Change 0-63
local ZOIA_BYPASS_CC = 60   -- ZOIA: CC60 0 = bypass, 127 = engaged

-- Timing (milliseconds) between messages in a scene
local HX_SETTLE_MS   = 150  -- after an HX preset change, before the snapshot
local ZOIA_SETTLE_MS = 120  -- after a ZOIA patch change, before any ZOIA CC
local GAP_MS         = 20   -- between all other messages

-- Don't resend the HX preset when it's already loaded (avoids the gap/trail cut
-- when moving between snapshots of the same preset). Stays accurate if the HX
-- reports preset changes back over USB (turn on "MIDI PC Send" on the HX Stomp).
local SKIP_SAME_PRESET = true

-- Optional names. They show on the screen and auto-name the scenes you store.
local HX_NAMES = {
  [1] = "GLASS", [2] = "PLEXI", [3] = "TAPE ROOM",
}
local ZOIA_NAMES = {
  [1] = "SHIMMER", [4] = "GRAIN", [6] = "PITCH WASH", [8] = "OCTAVE", [12] = "FROZEN",
}

--[[
  Default scenes (used until you store your own). 32 slots = 4 banks x 8.
    hx = HX preset (0-125) or nil to leave the preset alone
    s  = snapshot 1-3, or nil
    z  = ZOIA patch (0-63) or nil to leave ZOIA alone
    c  = colour 1-8
    n  = name
    x  = optional extra messages, e.g. "2:CC60=127;1:CC1=64;2:PC5"
         (channel:CCnumber=value or channel:PCprogram)
]]
local DEFAULT_SCENES = {
  [1] = { hx = 1, s = 1, z = 1,  c = 2, n = "CLEAN" },
  [2] = { hx = 1, s = 2, z = 4,  c = 3, n = "BUILD" },
  [3] = { hx = 2, s = 1, z = 6,  c = 1, n = "DRIVE" },
  [4] = { hx = 2, s = 3, z = 8,  c = 6, n = "LEAD" },
  [5] = { hx = 3, s = 2, z = 12, c = 4, n = "ATMOSPHERE" },
}

--[[ ============================================================
  Nothing below needs editing.
============================================================ ]]

local SLOTS = 32
local PER_BANK = 8

local function rgb(hex, a)
  local r = tonumber(hex:sub(1, 2), 16) / 255
  local g = tonumber(hex:sub(3, 4), 16) / 255
  local b = tonumber(hex:sub(5, 6), 16) / 255
  return Color(r, g, b, a or 1)
end

local PAPER  = rgb("ECE9E2")
local PANEL  = rgb("F7F5F0")
local INK    = rgb("151515")
local MUTED  = rgb("8C8880")
local FAINT  = rgb("C9C5BC")
local SIGNAL = rgb("FF4F12")
local SCENE_COLORS = {
  rgb("FF4F12"), rgb("3B3A37"), rgb("F2B705"), rgb("2D5BE3"),
  rgb("4E8A5B"), rgb("E0525E"), rgb("8E7CD6"), rgb("C9B99A"),
}

-- ---------- state ----------
local scenes = {}
local state = { hx = nil, s = nil, z = nil, zEngaged = true, tuner = false }
local active = nil          -- index of last recalled scene
local bank, ebank = 1, 1    -- perform bank, editor bank
local page = "scenes"
local dev = { hx = 1 }      -- DEVICES page preset selector
local b = { hx = 1, s = 1, z = 1, keepHx = false, keepZ = false, c = 1, x = nil } -- builder
local armed = nil           -- nil | "save" | "clear"
local undo = nil
local hint = "PICK A SOUND ON EACH SIDE, THEN SAVE"
local log = {}
local queue, qnext = {}, 0

-- ---------- helpers ----------
local cache = {}
local function get(name)
  local c = cache[name]
  if c == nil then
    c = root:findByName(name, true)
    cache[name] = c or false
  end
  return c or nil
end
local function setText(name, t)  local c = get(name); if c then c.values.text = t end end
local function setColor(name, col) local c = get(name); if c then c.properties.color = col end end
local function setTextColor(name, col) local c = get(name); if c then c.properties.textColor = col end end
local function setVisible(name, v) local c = get(name); if c then c.properties.visible = v end end

local function clamp(v, lo, hi) if v < lo then return lo elseif v > hi then return hi end return v end
local function fmtHx(n) return n and string.format("%03d", n) or "---" end
local function fmtZ(n)  return n and string.format("%02d", n) or "--" end
local function hxName(n) return (n and HX_NAMES[n]) or "" end
local function zName(n)  return (n and ZOIA_NAMES[n]) or "" end

local function copyScene(sc)
  if not sc then return nil end
  return { hx = sc.hx, s = sc.s, z = sc.z, c = sc.c, n = sc.n, x = sc.x }
end

-- ---------- persistence (stored in the root control's tag) ----------
local function clean(s) return (tostring(s or ""):gsub("[|\n]", " ")) end
local function serialize()
  local out = { "PS1" }
  for i = 1, SLOTS do
    local sc = scenes[i]
    if sc then
      out[#out + 1] = table.concat({
        i, sc.hx or "", sc.s or "", sc.z or "", sc.c or 1, clean(sc.n), clean(sc.x),
      }, "|")
    end
  end
  return table.concat(out, "\n")
end

local function deserialize(str)
  if type(str) ~= "string" or str:sub(1, 3) ~= "PS1" then return nil end
  local result = {}
  for line in str:gmatch("[^\n]+") do
    if line ~= "PS1" then
      local f = {}
      for field in (line .. "|"):gmatch("([^|]*)|") do f[#f + 1] = field end
      local i = tonumber(f[1])
      if i and i >= 1 and i <= SLOTS then
        result[i] = {
          hx = tonumber(f[2]), s = tonumber(f[3]), z = tonumber(f[4]),
          c = tonumber(f[5]) or 1, n = f[6] or "", x = (f[7] ~= "" and f[7]) or nil,
        }
      end
    end
  end
  return result
end

local function persist() self.tag = serialize() end

-- ---------- MIDI ----------
local function hex(m)
  local p = {}
  for i = 1, #m do p[i] = string.format("%02X", m[i]) end
  return table.concat(p, " ")
end

local function pushLog(line)
  table.insert(log, 1, line)
  while #log > 5 do table.remove(log) end
  for i = 1, 5 do setText("mon" .. i, log[i] or "") end
end

local function deviceFor(ch)
  if ch == HX_CH then return "HX" elseif ch == ZOIA_CH then return "ZOIA" end
  return "CH" .. ch
end

local function describe(m)
  local st = m[1] - (m[1] % 16)
  local ch = (m[1] % 16) + 1
  if st == 0xC0 then return deviceFor(ch) .. " PC " .. m[2] end
  if st == 0xB0 then return deviceFor(ch) .. " CC" .. m[2] .. "=" .. m[3] end
  return "CH" .. ch
end

local function valid(m)
  for i = 2, #m do if m[i] < 0 or m[i] > 127 then return false end end
  return true
end

local function txNow(m)
  if not valid(m) then pushLog("ERR invalid " .. hex(m)); return end
  sendMIDI(m, CONN)
  local d = describe(m)
  pushLog("TX " .. hex(m) .. "  " .. d)
  setText("status", "TX " .. d)
end

local function enqueue(m, wait) queue[#queue + 1] = { m = m, w = wait or GAP_MS } end
local function pc(ch, prog, wait) enqueue({ 0xC0 + ch - 1, prog }, wait) end
local function cc(ch, num, val, wait) enqueue({ 0xB0 + ch - 1, num, val }, wait) end

function update()
  if #queue > 0 then
    local now = getMillis()
    if now >= qnext then
      local item = table.remove(queue, 1)
      txNow(item.m)
      qnext = now + item.w
    end
  end
end

local function queueExtras(x)
  if not x then return end
  for item in x:gmatch("[^;]+") do
    local ch, kind, a, v = item:match("^%s*(%d+):(%a+)(%d+)=?(%d*)%s*$")
    ch, a, v = tonumber(ch), tonumber(a), tonumber(v)
    if ch and ch >= 1 and ch <= 16 and a then
      kind = kind:upper()
      if kind == "PC" then pc(ch, a, GAP_MS)
      elseif kind == "CC" and v then cc(ch, a, v, GAP_MS) end
    end
  end
end

local refresh -- forward

-- Send a scene-like table {hx, s, z, x}. Cancels anything still queued.
local function play(sc)
  queue = {}
  qnext = 0
  if sc.hx and not (SKIP_SAME_PRESET and state.hx == sc.hx) then
    pc(HX_CH, sc.hx, HX_SETTLE_MS)
    state.hx = sc.hx
    state.s = nil
  end
  if sc.s then
    cc(HX_CH, HX_SNAPSHOT_CC, sc.s - 1, GAP_MS)
    state.s = sc.s
  end
  if sc.z then
    pc(ZOIA_CH, sc.z, ZOIA_SETTLE_MS)
    state.z = sc.z
  end
  queueExtras(sc.x)
end

local function recall(i)
  local sc = scenes[i]
  if not sc then return end
  play(sc)
  active = i
  refresh()
end

-- ---------- builder ----------
local function autoName()
  local parts = {}
  if not b.keepHx then
    parts[#parts + 1] = (HX_NAMES[b.hx] or ("HX " .. fmtHx(b.hx)))
  end
  if not b.keepZ then
    parts[#parts + 1] = (ZOIA_NAMES[b.z] or ("Z" .. fmtZ(b.z)))
  end
  if #parts == 0 then return "SNAP " .. (b.s or "-") end
  return table.concat(parts, " / ")
end

local function builderScene()
  return {
    hx = (not b.keepHx) and b.hx or nil,
    s = b.s,
    z = (not b.keepZ) and b.z or nil,
    c = b.c, n = autoName(), x = b.x,
  }
end

local function loadIntoBuilder(sc)
  if not sc then return end
  b.keepHx = (sc.hx == nil); if sc.hx then b.hx = sc.hx end
  b.s = sc.s
  b.keepZ = (sc.z == nil); if sc.z then b.z = sc.z end
  b.c = sc.c or 1
  b.x = sc.x
end

-- ---------- rendering ----------
local function sceneInfo(sc)
  local h = sc.hx and fmtHx(sc.hx) or "KEEP"
  local s = sc.s and ("S" .. sc.s) or "S-"
  local z = sc.z and fmtZ(sc.z) or "KEEP"
  local extra = ""
  if sc.x then
    local n = 0
    for _ in sc.x:gmatch("[^;]+") do n = n + 1 end
    extra = "  +" .. n
  end
  return "HX " .. h .. "·" .. s .. "   Z " .. z .. extra
end

local function keyState(name, on, accent)
  setColor(name .. "_l", on and (accent or INK) or PANEL)
  setTextColor(name .. "_l", on and PAPER or INK)
end

local function renderTiles()
  for t = 1, PER_BANK do
    local i = (bank - 1) * PER_BANK + t
    local sc = scenes[i]
    local p = "tile" .. t
    setText(p .. "_num", string.format("%02d", i))
    if sc then
      local on = (active == i)
      setText(p .. "_name", sc.n ~= "" and sc.n or "UNTITLED")
      setText(p .. "_info", sceneInfo(sc))
      setText(p .. "_state", on and "● ON" or "")
      setColor(p .. "_bg", on and INK or PANEL)
      setColor(p .. "_sw", SCENE_COLORS[sc.c] or SCENE_COLORS[1])
      setTextColor(p .. "_name", on and PAPER or INK)
      setTextColor(p .. "_info", on and FAINT or MUTED)
      setTextColor(p .. "_num", on and SIGNAL or MUTED)
      setTextColor(p .. "_state", SIGNAL)
    else
      setText(p .. "_name", "—")
      setText(p .. "_info", "EMPTY")
      setText(p .. "_state", "")
      setColor(p .. "_bg", PAPER)
      setColor(p .. "_sw", FAINT)
      setTextColor(p .. "_name", FAINT)
      setTextColor(p .. "_info", FAINT)
      setTextColor(p .. "_num", FAINT)
    end
  end
  for k = 1, 4 do keyState("bank" .. k, bank == k) end
end

local function renderSlots()
  for t = 1, PER_BANK do
    local i = (ebank - 1) * PER_BANK + t
    local sc = scenes[i]
    local label = string.format("%02d", i) .. "  " .. (sc and (sc.n ~= "" and sc.n or "UNTITLED") or "—")
    setText("slot" .. t .. "_l", label)
    local col = PANEL
    if armed == "save" then col = rgb("FFE2D6") elseif armed == "clear" then col = rgb("F4D4D0") end
    setColor("slot" .. t .. "_l", col)
    setTextColor("slot" .. t .. "_l", sc and INK or MUTED)
    setColor("slot" .. t .. "_sw", sc and (SCENE_COLORS[sc.c] or SIGNAL) or FAINT)
  end
  for k = 1, 4 do keyState("ebank" .. k, ebank == k) end
end

local function renderBuilder()
  setText("bHx", b.keepHx and "KEEP" or fmtHx(b.hx))
  setText("bHxName", b.keepHx and "PRESET UNCHANGED" or hxName(b.hx))
  setText("bZ", b.keepZ and "KEEP" or fmtZ(b.z))
  setText("bZName", b.keepZ and "PATCH UNCHANGED" or zName(b.z))
  keyState("bS0", b.s == nil)
  for k = 1, 3 do keyState("bS" .. k, b.s == k) end
  keyState("bHxKeep", b.keepHx)
  keyState("bZKeep", b.keepZ)
  setColor("bColor_sw", SCENE_COLORS[b.c])
  keyState("bSave", armed == "save", SIGNAL)
  keyState("bClear", armed == "clear", rgb("D7341F"))
  setText("bHint", hint)
  setText("bExtras", b.x and ("EXTRAS KEPT: " .. b.x) or "")
end

local function renderDevices()
  setText("devHx", fmtHx(dev.hx))
  setText("devHxName", hxName(dev.hx))
  for k = 1, 3 do keyState("dS" .. k, state.s == k) end
  keyState("dTuner", state.tuner)
  for p = 0, ZOIA_PATCHES - 1 do keyState("zp" .. p, state.z == p) end
  keyState("dZOn", state.zEngaged)
  keyState("dZOff", not state.zEngaged)
end

local function renderHeader()
  local hx = fmtHx(state.hx) .. " · S" .. (state.s or "-")
  setText("hxReadout", hx)
  setText("hxReadoutName", hxName(state.hx))
  setText("zoiaReadout", fmtZ(state.z))
  setText("zoiaReadoutName", zName(state.z))
  -- quick strip
  for k = 1, 3 do keyState("qS" .. k, state.s == k) end
  keyState("qTuner", state.tuner)
  keyState("qByp", not state.zEngaged)
  setText("qZ", "Z " .. fmtZ(state.z))
end

local function renderNav()
  setVisible("pageDevices", page == "devices")
  setVisible("pageScenes", page == "scenes")
  setVisible("pageEdit", page == "edit")
  setVisible("navDevices_ind", page == "devices")
  setVisible("navScenes_ind", page == "scenes")
  setVisible("navEdit_ind", page == "edit")
  setTextColor("navDevices_l", page == "devices" and INK or MUTED)
  setTextColor("navScenes_l", page == "scenes" and INK or MUTED)
  setTextColor("navEdit_l", page == "edit" and INK or MUTED)
end

refresh = function()
  renderHeader()
  renderNav()
  if page == "scenes" then renderTiles() end
  if page == "edit" then renderBuilder(); renderSlots() end
  if page == "devices" then renderDevices() end
end

-- ---------- actions ----------
local function sendSnapshot(k)
  txNow({ 0xB0 + HX_CH - 1, HX_SNAPSHOT_CC, k - 1 })
  state.s = k
end

local function sendZoia(p)
  p = clamp(p, 0, ZOIA_PATCHES - 1)
  txNow({ 0xC0 + ZOIA_CH - 1, p })
  state.z = p
end

local function tap() txNow({ 0xB0 + HX_CH - 1, HX_TAP_CC, 127 }) end
local function tuner()
  state.tuner = not state.tuner
  txNow({ 0xB0 + HX_CH - 1, HX_TUNER_CC, state.tuner and 127 or 0 })
end
local function zoiaEngage(on)
  state.zEngaged = on
  txNow({ 0xB0 + ZOIA_CH - 1, ZOIA_BYPASS_CC, on and 127 or 0 })
end

local function slotTap(t)
  local i = (ebank - 1) * PER_BANK + t
  if armed == "save" then
    undo = { i = i, sc = copyScene(scenes[i]) }
    scenes[i] = builderScene()
    persist()
    armed = nil
    hint = "STORED IN " .. string.format("%02d", i) .. " · UNDO AVAILABLE"
  elseif armed == "clear" then
    if scenes[i] then
      undo = { i = i, sc = copyScene(scenes[i]) }
      scenes[i] = nil
      if active == i then active = nil end
      persist()
      hint = "CLEARED " .. string.format("%02d", i) .. " · UNDO AVAILABLE"
    end
    armed = nil
  else
    if scenes[i] then
      loadIntoBuilder(scenes[i])
      hint = "LOADED " .. string.format("%02d", i) .. " · CHANGE ONE SIDE, THEN SAVE"
    else
      hint = "SLOT " .. string.format("%02d", i) .. " IS EMPTY"
    end
  end
end

local ACTIONS = {
  navDevices = function() page = "devices" end,
  navScenes  = function() page = "scenes" end,
  navEdit    = function() page = "edit" end,

  qTuner = tuner, dTuner = tuner,
  qTap = tap, dTap = tap,
  qZdown = function() sendZoia((state.z or 0) - 1) end,
  qZup   = function() sendZoia((state.z or -1) + 1) end,
  qByp   = function() zoiaEngage(not state.zEngaged) end,
  dZOn   = function() zoiaEngage(true) end,
  dZOff  = function() zoiaEngage(false) end,

  devM10 = function() dev.hx = clamp(dev.hx - 10, 0, HX_PRESETS - 1) end,
  devM1  = function() dev.hx = clamp(dev.hx - 1, 0, HX_PRESETS - 1) end,
  devP1  = function() dev.hx = clamp(dev.hx + 1, 0, HX_PRESETS - 1) end,
  devP10 = function() dev.hx = clamp(dev.hx + 10, 0, HX_PRESETS - 1) end,
  devLoad = function()
    txNow({ 0xC0 + HX_CH - 1, dev.hx })
    state.hx = dev.hx; state.s = nil
  end,

  bHxM10 = function() b.keepHx = false; b.hx = clamp(b.hx - 10, 0, HX_PRESETS - 1) end,
  bHxM1  = function() b.keepHx = false; b.hx = clamp(b.hx - 1, 0, HX_PRESETS - 1) end,
  bHxP1  = function() b.keepHx = false; b.hx = clamp(b.hx + 1, 0, HX_PRESETS - 1) end,
  bHxP10 = function() b.keepHx = false; b.hx = clamp(b.hx + 10, 0, HX_PRESETS - 1) end,
  bZM10  = function() b.keepZ = false; b.z = clamp(b.z - 10, 0, ZOIA_PATCHES - 1) end,
  bZM1   = function() b.keepZ = false; b.z = clamp(b.z - 1, 0, ZOIA_PATCHES - 1) end,
  bZP1   = function() b.keepZ = false; b.z = clamp(b.z + 1, 0, ZOIA_PATCHES - 1) end,
  bZP10  = function() b.keepZ = false; b.z = clamp(b.z + 10, 0, ZOIA_PATCHES - 1) end,
  bS0 = function() b.s = nil end,
  bS1 = function() b.s = 1 end,
  bS2 = function() b.s = 2 end,
  bS3 = function() b.s = 3 end,
  bHxKeep = function() b.keepHx = not b.keepHx end,
  bZKeep  = function() b.keepZ = not b.keepZ end,
  bColor  = function() b.c = (b.c % #SCENE_COLORS) + 1 end,
  bAudition = function()
    play(builderScene())
    active = nil
    hint = "AUDITIONING · NOT SAVED"
  end,
  bSave = function()
    if armed == "save" then armed = nil; hint = "SAVE CANCELLED"
    else armed = "save"; hint = "TAP A SLOT TO STORE · TAP SAVE AGAIN TO CANCEL" end
  end,
  bClear = function()
    if armed == "clear" then armed = nil; hint = "CLEAR CANCELLED"
    else armed = "clear"; hint = "TAP A SLOT TO CLEAR · TAP CLEAR AGAIN TO CANCEL" end
  end,
  bCurrent = function()
    b.keepHx = (state.hx == nil); if state.hx then b.hx = state.hx end
    b.s = state.s
    b.keepZ = (state.z == nil); if state.z then b.z = state.z end
    b.x = nil
    hint = "LOADED FROM CURRENT HARDWARE STATE"
  end,
  bUndo = function()
    if undo then
      scenes[undo.i] = undo.sc
      persist()
      hint = "RESTORED " .. string.format("%02d", undo.i)
      undo = nil
    else
      hint = "NOTHING TO UNDO"
    end
  end,
}

local function handle(name)
  local n = name:match("^scene(%d)$")
  if n then recall((bank - 1) * PER_BANK + tonumber(n)); return end
  n = name:match("^bank(%d)$");  if n then bank = tonumber(n) end
  n = name:match("^ebank(%d)$"); if n then ebank = tonumber(n) end
  n = name:match("^slot(%d)$");  if n then slotTap(tonumber(n)) end
  n = name:match("^zp(%d+)$");   if n then sendZoia(tonumber(n)) end
  n = name:match("^[dq]S(%d)$"); if n then sendSnapshot(tonumber(n)) end
  local f = ACTIONS[name]
  if f then f() end
  refresh()
end

function onReceiveNotify(key, value)
  if key == "press" then handle(value) end
end

-- HX Stomp reports preset/snapshot changes made on the hardware (needs "MIDI PC Send" on).
function onReceiveMIDI(message, connections)
  local st = message[1] - (message[1] % 16)
  local ch = (message[1] % 16) + 1
  pushLog("RX " .. hex(message) .. "  " .. describe(message))
  if ch == HX_CH and st == 0xC0 then
    state.hx = message[2]; state.s = nil; active = nil
  elseif ch == HX_CH and st == 0xB0 and message[2] == HX_SNAPSHOT_CC and message[3] < HX_SNAPSHOTS then
    state.s = message[3] + 1
  elseif ch == ZOIA_CH and st == 0xC0 then
    state.z = message[2]
  end
  refresh()
end

function init()
  scenes = deserialize(self.tag)
  if not scenes then
    scenes = {}
    for i, sc in pairs(DEFAULT_SCENES) do scenes[i] = copyScene(sc) end
  end
  if HX_CH == ZOIA_CH then
    hint = "WARNING: HX_CH AND ZOIA_CH ARE THE SAME"
  end
  setText("status", "READY · CH " .. HX_CH .. "/" .. ZOIA_CH)
  setText("devHxTitle", "HX STOMP · CH " .. HX_CH .. " · USB")
  setText("devZTitle", "ZOIA · CH " .. ZOIA_CH .. " · VIA HX MIDI THRU")
  for i = 1, 5 do setText("mon" .. i, "") end
  refresh()
end
