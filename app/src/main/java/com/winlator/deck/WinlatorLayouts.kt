package com.winlator.deck

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Winlator's input-control profiles (`.icp`): a list of touch elements centred at fractions of the screen, sized in
 * hundredths of the screen width times their scale, each sending keyboard keys, mouse buttons or gamepad controls.
 */
object WinlatorLayouts {
    private const val BASE = "https://raw.githubusercontent.com/brunodev85/winlator/main/input_controls/"
    const val INDEX_URL = BASE + "index.txt"
    /** The smallest control side, as [InputSurfaceElement.bounded] allows. */
    private const val MIN_SIZE = .03f
    private const val MIN_FRACTION = .03f

    fun fileUrl(name: String) = BASE + URLEncoder.encode(name, "UTF-8").replace("+", "%20")

    /** The profile file names a community index lists. */
    fun parseIndex(text: String): List<String> = text.lineSequence().map { it.trim() }
        .filter { it.endsWith(".icp", ignoreCase = true) && it.length <= 128 && '/' !in it && '\\' !in it }.distinct().take(500).toList()

    fun isIcp(raw: String) = runCatching { JSONObject(raw).let { it.has("elements") && it.optJSONArray("elements") != null && it.has("cursorSpeed") } }.getOrDefault(false)

    /**
     * Whether a file uses something only this converter keeps: mouse or gamepad bindings, older key names, trackpads or key ranges.
     * DroidDeck's own exports send only keys, so they keep importing through [InputLayoutFile] with the sizes they were saved with.
     */
    fun needsConversion(raw: String): Boolean = runCatching {
        val elements = JSONObject(raw).getJSONArray("elements")
        val bound = (0 until elements.length()).mapNotNull { i ->
            elements.optJSONObject(i)?.let { e -> e.optString("type") to e.optJSONArray("bindings")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty() }
        }.filter { (type, bindings) -> type in setOf("TRACKPAD", "RANGE_BUTTON") || bindings.any { it.isNotBlank() && it != "NONE" } }
        // Keep existing key-only files on the compatible importer, including
        // layouts exceeding the legacy 64-control cap.
        bound.any { (type, bindings) ->
            type in setOf("TRACKPAD", "RANGE_BUTTON") || bindings.any { it.isNotBlank() && it != "NONE" && !InputLayoutFile.knows(it) }
        }
    }.getOrDefault(false)

    private val keys: Map<String, Int> = mapOf(
        "ESC" to 1, "1" to 2, "2" to 3, "3" to 4, "4" to 5, "5" to 6, "6" to 7, "7" to 8, "8" to 9, "9" to 10, "0" to 11,
        "MINUS" to 12, "EQUAL" to 13, "BKSP" to 14, "TAB" to 15, "Q" to 16, "W" to 17, "E" to 18, "R" to 19, "T" to 20, "Y" to 21,
        "U" to 22, "I" to 23, "O" to 24, "P" to 25, "BRACKET_LEFT" to 26, "BRACKET_RIGHT" to 27, "ENTER" to 28, "CTRL_L" to 29,
        "A" to 30, "S" to 31, "D" to 32, "F" to 33, "G" to 34, "H" to 35, "J" to 36, "K" to 37, "L" to 38, "SEMICOLON" to 39,
        "APOSTROPHE" to 40, "GRAVE" to 41, "SHIFT_L" to 42, "BACKSLASH" to 43, "Z" to 44, "X" to 45, "C" to 46, "V" to 47,
        "B" to 48, "N" to 49, "M" to 50, "COMMA" to 51, "PERIOD" to 52, "SLASH" to 53, "SHIFT_R" to 54, "KP_MULTIPLY" to 55,
        "ALT_L" to 56, "SPACE" to 57, "CAPS_LOCK" to 58, "F1" to 59, "F2" to 60, "F3" to 61, "F4" to 62, "F5" to 63, "F6" to 64,
        "F7" to 65, "F8" to 66, "F9" to 67, "F10" to 68, "NUM_LOCK" to 69, "SCROLL_LOCK" to 70, "KP_7" to 71, "KP_8" to 72,
        "KP_9" to 73, "KP_SUBTRACT" to 74, "KP_4" to 75, "KP_5" to 76, "KP_6" to 77, "KP_ADD" to 78, "KP_1" to 79, "KP_2" to 80,
        "KP_3" to 81, "KP_0" to 82, "KP_DEL" to 83, "F11" to 87, "F12" to 88, "KP_ENTER" to 96, "CTRL_R" to 97, "KP_DIVIDE" to 98,
        "PRTSCN" to 99, "ALT_R" to 100, "HOME" to 102, "UP" to 103, "PG_UP" to 104, "PRIOR" to 104, "LEFT" to 105, "RIGHT" to 106,
        "END" to 107, "DOWN" to 108, "PG_DOWN" to 109, "NEXT" to 109, "INSERT" to 110, "DEL" to 111,
        // Older profiles name the left modifiers without a side.
        "SHIFT" to 42, "CTRL" to 29, "ALT" to 56,
    )

    private val gamepad: Map<String, InputControl> = mapOf(
        "A" to InputControl.A, "B" to InputControl.B, "X" to InputControl.X, "Y" to InputControl.Y,
        "L1" to InputControl.LB, "R1" to InputControl.RB, "L2" to InputControl.LT, "R2" to InputControl.RT,
        "L3" to InputControl.L3, "R3" to InputControl.R3, "SELECT" to InputControl.SELECT, "START" to InputControl.START,
    )

    private val dpad = mapOf("UP" to InputControl.UP, "RIGHT" to InputControl.RIGHT, "DOWN" to InputControl.DOWN, "LEFT" to InputControl.LEFT)

    private val ranges = mapOf(
        "FROM_A_TO_Z" to ('A'..'Z').map { it.toString() }, "FROM_0_TO_9" to (listOf("0") + ('1'..'9').map { it.toString() }),
        "FROM_F1_TO_F12" to (1..12).map { "F$it" }, "FROM_NP0_TO_NP9" to (0..9).map { "KP_$it" },
    )

    private fun key(binding: String) = keys[binding.removePrefix("KEY_")]?.takeIf { binding.startsWith("KEY_") }

    /** What one button binding does here, or null when it has no button equivalent. */
    internal fun buttonAction(binding: String): InputAction? = when {
        binding.startsWith("KEY_") -> key(binding)?.let { InputAction.Keys(listOf(it)) }
        binding == "MOUSE_LEFT_BUTTON" -> InputAction.MouseButton(272)
        binding == "MOUSE_RIGHT_BUTTON" -> InputAction.MouseButton(273)
        binding == "MOUSE_MIDDLE_BUTTON" -> InputAction.MouseButton(274)
        binding.startsWith("GAMEPAD_BUTTON_") -> gamepad[binding.removePrefix("GAMEPAD_BUTTON_")]?.let { InputAction.Native(it) }
        binding.startsWith("GAMEPAD_DPAD_") -> dpad[binding.removePrefix("GAMEPAD_DPAD_")]?.let { InputAction.Native(it) }
        else -> null
    }

    /** What four direction bindings (up, right, down, left) do on a stick, D-pad or trackpad. */
    private fun directionAction(bindings: List<String>, kind: InputElementKind): InputAction {
        val all = bindings.take(4)
        return when {
            all.any { it.startsWith("GAMEPAD_LEFT_THUMB") } -> if (kind == InputElementKind.DPAD) InputAction.Native() else InputAction.Native(InputControl.LS)
            all.any { it.startsWith("GAMEPAD_RIGHT_THUMB") } -> if (kind == InputElementKind.DPAD) InputAction.Native() else InputAction.Native(InputControl.RS)
            all.any { it.startsWith("GAMEPAD_DPAD") } -> if (kind == InputElementKind.DPAD) InputAction.Native() else InputAction.Native(InputControl.LS)
            all.any { it.startsWith("MOUSE_MOVE") } -> InputAction.Pointer()
            all.any { it.startsWith("KEY_") } -> all.map { key(it) ?: 0 }.let { InputAction.Directions(it[0], it[1], it[2], it[3]) }
            else -> InputAction.Disabled
        }
    }

    private fun label(binding: String): String = when {
        binding.startsWith("KEY_") -> binding.removePrefix("KEY_").replace('_', ' ')
        binding.startsWith("MOUSE_") -> binding.removePrefix("MOUSE_").removeSuffix("_BUTTON").replace('_', ' ')
        binding.startsWith("GAMEPAD_BUTTON_") -> binding.removePrefix("GAMEPAD_BUTTON_")
        binding.startsWith("GAMEPAD_DPAD_") -> binding.removePrefix("GAMEPAD_")
        else -> binding.replace('_', ' ')
    }.lowercase().replaceFirstChar { it.uppercase() }.take(80)

    /** Converts an `.icp` file for a [width]×[height] screen into a layout and the actions of its controls. */
    fun import(raw: String, fallbackName: String, screen: InputLayoutScreen, screenWidth: Int, screenHeight: Int,
        id: String = newInputId(), bindingsId: String = newInputId()): Pair<SavedInputLayout, SavedInputBindings>? = runCatching {
        require(raw.length <= 1_000_000)
        val (width, height) = InputLayoutFile.landscape(screenWidth, screenHeight)
        val doc = JSONObject(raw)
        val source = doc.getJSONArray("elements")
        val aspect = (width.coerceAtLeast(1).toFloat() / height.coerceAtLeast(1)).coerceIn(.05f, 20f)
        val elements = mutableListOf<InputSurfaceElement>()
        val actions = mutableMapOf<String, InputAction>()
        fun placeRect(kind: InputElementKind, name: String, x: Float, y: Float, w: Float, h: Float, action: InputAction,
            shape: InputButtonShape = InputButtonShape.ROUNDED, toggle: Boolean = false, icon: Int = 0) {
            // Too many controls fails the import instead of leaving some out.
            require(elements.size < 64)
            val control = (action as? InputAction.Native)?.target ?: kind.control
            val element = InputSurfaceElement(control, x, y, w, h, newInputId(), kind, name.ifBlank { "?" }.take(80),
                toggle = toggle && (kind == InputElementKind.BUTTON || kind == InputElementKind.TRIGGER), icon = icon, buttonShape = shape).bounded()
            elements += element
            actions[element.id] = action.takeIf { it.validFor(element) } ?: InputAction.Disabled
        }
        fun place(kind: InputElementKind, name: String, cx: Float, cy: Float, baseW: Double, baseH: Double, scale: Double, action: InputAction,
            shape: InputButtonShape = InputButtonShape.ROUNDED, toggle: Boolean = false, icon: Int = 0) {
            val baseHeight = baseH * aspect
            val fit = minOf(1.0, 1.0 / (2 * baseW * scale * .01), 1.0 / (2 * baseHeight * scale * .01))
            val baseLargest = maxOf(baseW, baseHeight)
            val ratio = minOf(baseW, baseHeight) / baseLargest
            val target = minOf(.5, maxOf(baseLargest * scale * .01 * fit, MIN_FRACTION / 2 / ratio))
            val w = (baseW / baseLargest * target).toFloat().coerceAtLeast(MIN_FRACTION / 2)
            val h = (baseHeight / baseLargest * target).toFloat().coerceAtLeast(MIN_FRACTION / 2)
            placeRect(kind, name, (cx - w).coerceIn(0f, (1f - 2 * w).coerceAtLeast(0f)), (cy - h).coerceIn(0f, (1f - 2 * h).coerceAtLeast(0f)), 2 * w, 2 * h, action, shape, toggle, icon)
        }
        for (i in 0 until source.length()) {
            val e = source.optJSONObject(i) ?: continue
            val bindings = e.optJSONArray("bindings")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            val scale = e.optDouble("scale", 1.0).takeIf { !it.isNaN() && it > 0.0 }?.coerceAtMost(100.0) ?: 1.0
            val cx = e.optDouble("x", .5).toFloat(); val cy = e.optDouble("y", .5).toFloat()
            val text = e.optString("text").trim()
            val shape = when (e.optString("shape")) { "CIRCLE" -> InputButtonShape.CIRCLE; "RECT", "SQUARE" -> InputButtonShape.RECTANGLE; else -> InputButtonShape.ROUNDED }
            when (e.optString("type")) {
                "BUTTON" -> {
                    val bound = bindings.filter { it != "NONE" && it.isNotBlank() }
                    val binding = bound.firstOrNull()
                    // A button presses every bound slot at once, so several keys make one chord.
                    val chord = bound.mapNotNull(::key).distinct().take(8)
                    val action = when {
                        binding == null -> InputAction.Disabled
                        bound.size > 1 && chord.size == bound.size -> InputAction.Keys(chord)
                        else -> buttonAction(binding) ?: InputAction.Disabled
                    }
                    val trigger = action is InputAction.Native && (action.target == InputControl.LT || action.target == InputControl.RT)
                    val ratio = e.optDouble("aspect", 2.0).takeIf { !it.isNaN() && it > 0.0 }?.coerceAtMost(1e6)?.toFloat() ?: 2f
                    val (hw, hh) = when (e.optString("shape")) { "", "RECT", "ROUND_RECT" -> 2f * ratio to 2f; "SQUARE" -> 2.5f to 2.5f; else -> 3f to 3f }
                    val name = text.ifEmpty {
                        when {
                            binding == null -> ""
                            chord.size > 1 && chord.size == bound.size -> bound.joinToString("+") { label(it) }.take(80)
                            else -> label(binding)
                        }
                    }
                    val iconId = e.optInt("iconId", 0)
                    val icon = InputButtonIcons.assetCode(iconId).takeIf { InputButtonIcons.isAssetIcon(it) } ?: 0
                    place(if (trigger) InputElementKind.TRIGGER else InputElementKind.BUTTON, name, cx, cy, hw.toDouble(), hh.toDouble(), scale,
                        action, shape, e.optBoolean("toggleSwitch"), icon)
                }
                "D_PAD" -> place(InputElementKind.DPAD, text.ifEmpty { "D-pad" }, cx, cy, 7.0, 7.0, scale, directionAction(bindings, InputElementKind.DPAD))
                "STICK" -> place(InputElementKind.STICK, text.ifEmpty { "Stick" }, cx, cy, 6.0, 6.0, scale, directionAction(bindings, InputElementKind.STICK), shape = InputButtonShape.CIRCLE)
                // Key directions stay keys; a trackpad sending gamepad sticks has no trackpad equivalent here, so it moves the pointer.
                "TRACKPAD" -> place(InputElementKind.TRACKPAD, text.ifEmpty { "Trackpad" }, cx, cy, 6.0, 6.0, scale,
                    directionAction(bindings, InputElementKind.TRACKPAD).takeIf { it is InputAction.Directions || it is InputAction.Pointer } ?: InputAction.Pointer())
                "RANGE_BUTTON" -> {
                    // Winlator scrolls a window of [bindings.size] keys through the range; every key gets its own button here,
                    // in rows (or columns) as long as that window.
                    val range = ranges[e.optString("range", "FROM_A_TO_Z")] ?: continue
                    val across = bindings.size.coerceIn(1, range.size)
                    val vertical = e.optInt("orientation", 0) == 1
                    // Cells are never smaller than the smallest control, and a block bigger than the screen shrinks to fit it,
                    // so the keys never overlap; then the whole block moves onto the screen.
                    val lines = (range.size + across - 1) / across
                    val cols = if (vertical) lines else across
                    val rows = if (vertical) across else lines
                    val cellW = maxOf((4 * scale * .01).toFloat(), MIN_SIZE).coerceAtMost(1f / cols)
                    val cellH = maxOf((4 * scale * .01 * aspect).toFloat(), MIN_SIZE).coerceAtMost(1f / rows)
                    val blockW = cols * cellW; val blockH = rows * cellH
                    val left = (if (vertical) cx - cellW / 2 else cx - blockW / 2).coerceIn(0f, (1f - blockW).coerceAtLeast(0f))
                    val top = (if (vertical) cy - blockH / 2 else cy - cellH / 2).coerceIn(0f, (1f - blockH).coerceAtLeast(0f))
                    for ((n, name) in range.withIndex()) {
                        val code = keys[name] ?: continue
                        val col = if (vertical) n / across else n % across
                        val row = if (vertical) n % across else n / across
                        placeRect(InputElementKind.BUTTON, label("KEY_$name"), left + col * cellW, top + row * cellH, cellW, cellH,
                            InputAction.Keys(listOf(code)), shape)
                    }
                }
            }
        }
        require(elements.isNotEmpty())
        val name = doc.optString("name").trim().take(80).ifEmpty { fallbackName.trim().take(80) }.ifEmpty { "Winlator" }
        val theme = doc.optString("deckTheme").trim().takeIf { it.isNotEmpty() }
        val layout = SavedInputLayout(id, name, elements, screen = screen, aspect = aspect, style = InputSurfaceStyle(tint = null), theme = theme)
        layout to SavedInputBindings(bindingsId, name, false, id, elements = actions)
    }.getOrNull()

    private val keyNames: Map<Int, String> = keys.entries.fold(LinkedHashMap()) { m, (name, code) -> m.apply { putIfAbsent(code, name) } }

    private val gamepadButton: Map<InputControl, String> = gamepad.entries.associate { (name, control) -> control to "GAMEPAD_BUTTON_$name" }

    private val dpadButton: Map<InputControl, String> = dpad.entries.associate { (name, control) -> control to "GAMEPAD_DPAD_$name" }

    private val mouseButton: Map<Int, String> = mapOf(272 to "MOUSE_LEFT_BUTTON", 273 to "MOUSE_RIGHT_BUTTON", 274 to "MOUSE_MIDDLE_BUTTON")

    private fun keyName(code: Int) = keyNames[code].orEmpty()

    /** The button bindings an action sends, `NONE` per entry when it has no `.icp` button equivalent. */
    private fun buttonBindings(action: InputAction): List<String> = when (action) {
        is InputAction.Keys -> action.codes.map { code -> keyName(code).takeIf { it.isNotEmpty() }?.let { "KEY_$it" } ?: "NONE" }
        is InputAction.MouseButton -> listOf(mouseButton[action.code] ?: "NONE")
        is InputAction.Native -> action.target?.let { (gamepadButton[it] ?: dpadButton[it])?.let { b -> listOf(b) } }.orEmpty()
        else -> emptyList()
    }

    /** The four direction bindings (up, right, down, left) an action sends on a stick, D-pad or trackpad. */
    private fun directionBindings(action: InputAction): List<String> = when (action) {
        is InputAction.Native -> when (action.target) {
            InputControl.LS -> listOf("GAMEPAD_LEFT_THUMB_UP", "GAMEPAD_LEFT_THUMB_RIGHT", "GAMEPAD_LEFT_THUMB_DOWN", "GAMEPAD_LEFT_THUMB_LEFT")
            InputControl.RS -> listOf("GAMEPAD_RIGHT_THUMB_UP", "GAMEPAD_RIGHT_THUMB_RIGHT", "GAMEPAD_RIGHT_THUMB_DOWN", "GAMEPAD_RIGHT_THUMB_LEFT")
            else -> listOf("GAMEPAD_DPAD_UP", "GAMEPAD_DPAD_RIGHT", "GAMEPAD_DPAD_DOWN", "GAMEPAD_DPAD_LEFT")
        }
        is InputAction.Pointer -> listOf("MOUSE_MOVE_UP", "MOUSE_MOVE_RIGHT", "MOUSE_MOVE_DOWN", "MOUSE_MOVE_LEFT")
        is InputAction.Directions -> listOf("KEY_" + keyName(action.up), "KEY_" + keyName(action.right), "KEY_" + keyName(action.down), "KEY_" + keyName(action.left))
        else -> listOf("NONE", "NONE", "NONE", "NONE")
    }

    /**
     * Serialises a layout and its element actions back to the standard `.icp` JSON Winlator reads, so saves from the
     * deck editor stay openable by the legacy `ControlsEditorActivity` and vice versa.
     */
    fun export(layout: SavedInputLayout, bindings: SavedInputBindings?): String {
        val doc = JSONObject()
        doc.put("name", layout.name.ifBlank { "Winlator" })
        doc.put("cursorSpeed", 1.0)
        val aspect = layout.aspect.takeIf { it > 0f } ?: (16f / 9f)
        val arr = JSONArray()
        for (element in layout.elements) {
            val action = bindings?.action(element) ?: InputAction.Native()
            val cx = (element.x + element.width / 2).coerceIn(0f, 1f)
            val cy = (element.y + element.height / 2).coerceIn(0f, 1f)
            val e = JSONObject()
            e.put("text", element.name)
            if (element.toggle) e.put("toggleSwitch", true)
            when (element.kind) {
                InputElementKind.BUTTON, InputElementKind.TRIGGER -> {
                    e.put("type", "BUTTON")
                    val shape = when (element.buttonShape) {
                        InputButtonShape.CIRCLE -> "CIRCLE"
                        InputButtonShape.RECTANGLE -> "RECT"
                        else -> "ROUND_RECT"
                    }
                    e.put("shape", shape)
                    val baseW = if (element.buttonShape == InputButtonShape.CIRCLE) 3f
                        else 2f * (element.width / element.height.coerceAtLeast(.01f) * aspect)
                    if (element.buttonShape != InputButtonShape.CIRCLE) e.put("aspect", (baseW / 2f).toDouble())
                    e.put("scale", scaleOf(element, baseW).toDouble())
                    val bound = buttonBindings(action).filter { it != "NONE" }
                    putBindings(e, if (bound.isEmpty()) listOf("NONE") else bound)
                    if (InputButtonIcons.isAssetIcon(element.icon)) e.put("iconId", InputButtonIcons.assetIndex(element.icon))
                }
                InputElementKind.DPAD -> {
                    e.put("type", "D_PAD")
                    e.put("scale", scaleOf(element, 7f).toDouble())
                    putBindings(e, directionBindings(action))
                }
                InputElementKind.STICK -> {
                    e.put("type", "STICK")
                    e.put("scale", scaleOf(element, 6f).toDouble())
                    putBindings(e, directionBindings(action))
                }
                InputElementKind.TRACKPAD -> {
                    e.put("type", "TRACKPAD")
                    e.put("scale", scaleOf(element, 6f).toDouble())
                    putBindings(e, directionBindings(action))
                }
            }
            e.put("x", cx.toDouble())
            e.put("y", cy.toDouble())
            arr.put(e)
        }
        doc.put("elements", arr)
        if (!layout.theme.isNullOrBlank()) doc.put("deckTheme", layout.theme)
        return doc.toString(2)
    }

    private fun scaleOf(element: InputSurfaceElement, baseW: Float) =
        (element.width / 2f * 100f / baseW).coerceIn(.05f, 100f)

    private fun putBindings(e: JSONObject, bindings: List<String>) {
        val a = JSONArray()
        bindings.forEach { a.put(it) }
        e.put("bindings", a)
    }
}