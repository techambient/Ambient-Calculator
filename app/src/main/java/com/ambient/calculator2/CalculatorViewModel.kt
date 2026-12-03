package com.ambient.calculator2

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*

class SyntaxErrorException(message: String) : Exception(message)

data class DisplayState(
    val display: String,
    val result: String,
    val cursorPosition: Int = 0
)

data class UpdateInfo(
    val latestVersion: String,
    val changelog: String
)

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("calculator_prefs", Context.MODE_PRIVATE)

    var display by mutableStateOf("")
        private set

    var result by mutableStateOf("")
        private set

    var errorMessage by mutableStateOf("")
        private set

    var cursorPosition by mutableIntStateOf(0)
        private set

    var livePreview by mutableStateOf("")
        private set

    var isAdvancedMode by mutableStateOf(prefs.getBoolean("advanced_mode", false))
        private set

    var isBusinessMode by mutableStateOf(prefs.getBoolean("business_mode", false))
        private set

    var isAmoledMode by mutableStateOf(prefs.getBoolean("amoled_mode", false))
        private set

    var isIncognitoMode by mutableStateOf(prefs.getBoolean("incognito_mode", false))
        private set

    var isHapticEnabled by mutableStateOf(prefs.getBoolean("haptic_enabled", false))
        private set

    var isAutoCopyEnabled by mutableStateOf(prefs.getBoolean("auto_copy_enabled", true))
        private set

    var isKeepAwakeEnabled by mutableStateOf(prefs.getBoolean("keep_awake_enabled", false))
        private set

    var isGradientBackgroundEnabled by mutableStateOf(prefs.getBoolean("gradient_background_enabled", true))
        private set

    var history by mutableStateOf(loadCompressedHistory())
        private set

    var updateInfo by mutableStateOf<UpdateInfo?>(null)
        private set

    private var previewJob: Job? = null

    fun onAction(action: CalculatorAction) {
        when (action) {
            is CalculatorAction.Number -> enterNumber(action.number)
            is CalculatorAction.Operator -> enterOperator(action.operator)
            is CalculatorAction.Clear -> clear()
            is CalculatorAction.ClearEntry -> clearEntry()
            is CalculatorAction.Backspace -> backspace()
            is CalculatorAction.Decimal -> enterDecimal()
            is CalculatorAction.Calculate -> calculate()
            is CalculatorAction.ToggleMode -> {
                isAdvancedMode = !isAdvancedMode
                prefs.edit().putBoolean("advanced_mode", isAdvancedMode).apply()
            }
            is CalculatorAction.ToggleBusinessMode -> {
                isBusinessMode = !isBusinessMode
                prefs.edit().putBoolean("business_mode", isBusinessMode).apply()
            }
            is CalculatorAction.ToggleAmoledMode -> {
                isAmoledMode = !isAmoledMode
                prefs.edit().putBoolean("amoled_mode", isAmoledMode).apply()
            }
            is CalculatorAction.ToggleIncognitoMode -> {
                isIncognitoMode = !isIncognitoMode
                prefs.edit().putBoolean("incognito_mode", isIncognitoMode).apply()
            }
            is CalculatorAction.ToggleHaptic -> {
                isHapticEnabled = !isHapticEnabled
                prefs.edit().putBoolean("haptic_enabled", isHapticEnabled).apply()
            }
            is CalculatorAction.ToggleAutoCopy -> {
                isAutoCopyEnabled = !isAutoCopyEnabled
                prefs.edit().putBoolean("auto_copy_enabled", isAutoCopyEnabled).apply()
            }
            is CalculatorAction.ToggleKeepAwake -> {
                isKeepAwakeEnabled = !isKeepAwakeEnabled
                prefs.edit().putBoolean("keep_awake_enabled", isKeepAwakeEnabled).apply()
            }
            is CalculatorAction.ToggleGradientBackground -> {
                isGradientBackgroundEnabled = !isGradientBackgroundEnabled
                prefs.edit().putBoolean("gradient_background_enabled", isGradientBackgroundEnabled).apply()
            }
            is CalculatorAction.Function -> enterFunction(action.function)
            is CalculatorAction.Constant -> enterConstant(action.constant)
            is CalculatorAction.Sign -> changeSign()
            is CalculatorAction.ClearHistory -> {
                history = emptyList()
                saveCompressedHistory(emptyList())
            }
            is CalculatorAction.DeleteHistoryItem -> {
                val updated = history.filterNot { it.timestamp == action.item.timestamp && it.expression == action.item.expression }
                history = updated
                saveCompressedHistory(updated)
            }
            is CalculatorAction.SelectHistory -> {
                saveStateForUndo()
                display = action.item.expression
                result = action.item.result
                cursorPosition = display.length
                updatePreview(immediate = true)
            }
            is CalculatorAction.MoveCursor -> {
                cursorPosition = action.position.coerceIn(0, display.length)
            }
            is CalculatorAction.Undo -> undo()
            is CalculatorAction.Redo -> redo()
        }
        if (action !is CalculatorAction.Calculate && action !is CalculatorAction.SelectHistory && action !is CalculatorAction.Undo && action !is CalculatorAction.Redo && action !is CalculatorAction.MoveCursor) {
            updatePreview(immediate = false)
        }
    }

    private fun updatePreview(immediate: Boolean) {
        previewJob?.cancel()
        if (display.isEmpty()) {
            livePreview = ""
            return
        }
        
        previewJob = viewModelScope.launch(Dispatchers.Default) {
            if (!immediate) {
                delay(300) // Increased debounce to 300ms to eliminate typing lag and hangs
            }
            try {
                val evalResult = ExpressionEvaluator(display, isBusinessMode).evaluate()
                val formatted = formatResult(evalResult)
                launch(Dispatchers.Main) {
                    livePreview = formatted
                }
            } catch (e: Exception) {
                launch(Dispatchers.Main) {
                    livePreview = ""
                }
            }
        }
    }

    private val undoStack = ArrayDeque<DisplayState>()
    private val redoStack = ArrayDeque<DisplayState>()

    private fun saveStateForUndo() {
        val currentState = DisplayState(display, result, cursorPosition)
        if (undoStack.isEmpty() || undoStack.last() != currentState) {
            undoStack.addLast(currentState)
            if (undoStack.size > 50) {
                undoStack.removeFirst()
            }
        }
        redoStack.clear()
    }

    private fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.addLast(DisplayState(display, result, cursorPosition))
            val previousState = undoStack.removeLast()
            display = previousState.display
            result = previousState.result
            cursorPosition = previousState.cursorPosition.coerceIn(0, display.length)
            updatePreview(immediate = true)
        }
    }

    private fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.addLast(DisplayState(display, result, cursorPosition))
            val nextState = redoStack.removeLast()
            display = nextState.display
            result = nextState.result
            cursorPosition = nextState.cursorPosition.coerceIn(0, display.length)
            updatePreview(immediate = true)
        }
    }

    private fun insertTextAtCursor(textToInsert: String) {
        if (result == "Error") {
            result = ""
        }
        errorMessage = ""
        val pos = cursorPosition.coerceIn(0, display.length)
        display = display.substring(0, pos) + textToInsert + display.substring(pos)
        cursorPosition = pos + textToInsert.length
    }

    private fun deleteTextAtCursor() {
        if (result == "Error") {
            result = ""
        }
        errorMessage = ""
        val pos = cursorPosition.coerceIn(0, display.length)
        if (pos > 0 && display.isNotEmpty()) {
            display = display.substring(0, pos - 1) + display.substring(pos)
            cursorPosition = pos - 1
        }
    }

    private fun enterNumber(number: Int) {
        saveStateForUndo()
        if (result.isNotEmpty() && display == result) {
            display = ""
            result = ""
            cursorPosition = 0
        }
        insertTextAtCursor(number.toString())
    }

    private fun enterOperator(operator: String) {
        saveStateForUndo()
        if (display.isEmpty()) {
            if (operator == "-") insertTextAtCursor("-")
            return
        }
        val pos = cursorPosition.coerceIn(0, display.length)
        if (pos > 0 && isOperator(display[pos - 1])) {
            display = display.substring(0, pos - 1) + operator + display.substring(pos)
            cursorPosition = pos
        } else {
            insertTextAtCursor(operator)
        }
    }

    private fun enterFunction(function: String) {
        saveStateForUndo()
        val pos = cursorPosition.coerceIn(0, display.length)
        if (pos > 0 && (display[pos - 1].isDigit() || display[pos - 1] == ')' || display[pos - 1] == 'π' || display[pos - 1] == 'e')) {
            insertTextAtCursor("*$function(")
        } else {
            insertTextAtCursor("$function(")
        }
    }

    private fun enterConstant(constant: String) {
        saveStateForUndo()
        val pos = cursorPosition.coerceIn(0, display.length)
        if (pos > 0 && (display[pos - 1].isDigit() || display[pos - 1] == ')' || display[pos - 1] == 'π' || display[pos - 1] == 'e')) {
            insertTextAtCursor("*$constant")
        } else {
            insertTextAtCursor(constant)
        }
    }

    private fun enterDecimal() {
        saveStateForUndo()
        if (display.isEmpty()) {
            insertTextAtCursor("0.")
            return
        }
        val pos = cursorPosition.coerceIn(0, display.length)
        if (pos == 0 || isOperator(display[pos - 1]) || display[pos - 1] == '(') {
            insertTextAtCursor("0.")
        } else {
            insertTextAtCursor(".")
        }
    }

    private fun clear() {
        saveStateForUndo()
        display = ""
        result = ""
        cursorPosition = 0
        errorMessage = ""
    }

    private fun clearEntry() {
        saveStateForUndo()
        display = ""
        cursorPosition = 0
        errorMessage = ""
    }

    private fun backspace() {
        saveStateForUndo()
        deleteTextAtCursor()
    }

    private fun changeSign() {
        saveStateForUndo()
        if (display.startsWith("-")) {
            display = display.substring(1)
            cursorPosition = (cursorPosition - 1).coerceAtLeast(0)
        } else {
            display = "-$display"
            cursorPosition += 1
        }
    }

    private fun calculate() {
        if (display.isEmpty()) return
        saveStateForUndo()
        try {
            val evalResult = ExpressionEvaluator(display, isBusinessMode).evaluate()
            val formattedResult = formatResult(evalResult)
            
            if (!isIncognitoMode) {
                val updatedHistory = listOf(HistoryItem(display, formattedResult)) + history
                history = updatedHistory
                saveCompressedHistory(updatedHistory)
            }
            
            result = formattedResult
            display = formattedResult 
            cursorPosition = display.length
            errorMessage = ""
            livePreview = "" 
        } catch (e: SyntaxErrorException) {
            result = "Error"
            errorMessage = e.message ?: "Syntax Error"
            livePreview = ""
        } catch (e: Exception) {
            result = "Error"
            errorMessage = e.message ?: "Invalid Expression"
            livePreview = ""
        }
    }

    private fun saveCompressedHistory(items: List<HistoryItem>) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (items.isEmpty()) {
                    prefs.edit().remove("compressed_history").apply()
                    return@launch
                }
                
                val sb = StringBuilder()
                for (item in items) {
                    sb.append(item.expression).append('\u001F')
                      .append(item.result).append('\u001F')
                      .append(item.timestamp).append('\u001E')
                }
                
                val inputBytes = sb.toString().toByteArray(Charsets.UTF_8)
                val bos = java.io.ByteArrayOutputStream()
                java.util.zip.GZIPOutputStream(bos).use { gzip ->
                    gzip.write(inputBytes)
                }
                val compressedBytes = bos.toByteArray()
                val encodedString = android.util.Base64.encodeToString(compressedBytes, android.util.Base64.NO_WRAP)
                
                prefs.edit().putString("compressed_history", encodedString).apply()
            } catch (e: Exception) { }
        }
    }

    private fun loadCompressedHistory(): List<HistoryItem> {
        val encodedString = prefs.getString("compressed_history", null) ?: return emptyList()
        return try {
            val compressedBytes = android.util.Base64.decode(encodedString, android.util.Base64.NO_WRAP)
            val bis = java.io.ByteArrayInputStream(compressedBytes)
            val decompressedBytes = java.util.zip.GZIPInputStream(bis).use { gzip ->
                gzip.readBytes()
            }
            val text = String(decompressedBytes, Charsets.UTF_8)
            val resultList = mutableListOf<HistoryItem>()
            
            val recordTokens = text.split('\u001E')
            for (token in recordTokens) {
                if (token.isEmpty()) continue
                val fields = token.split('\u001F')
                if (fields.size >= 3) {
                    val expr = fields[0]
                    val res = fields[1]
                    val ts = fields[2].toLongOrNull() ?: System.currentTimeMillis()
                    resultList.add(HistoryItem(expr, res, ts))
                }
            }
            resultList
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun formatResult(value: Double): String {
        if (value.isInfinite() || value.isNaN()) return "Error"
        val longVal = value.toLong()
        return if (value == longVal.toDouble()) {
            longVal.toString()
        } else {
            val formatted = "%.10f".format(value).trimEnd('0').trimEnd('.')
            if (formatted == "-0") "0" else formatted
        }
    }

    fun checkForUpdates(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val url = java.net.URL("https://techambient.github.io/Ambient-Calculator/version_update.txt")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                conn.requestMethod = "GET"

                if (conn.responseCode == 200) {
                    val versionText = conn.inputStream.bufferedReader().use { it.readText() }.trim()
                    val latestVerNum = versionText.toDoubleOrNull()

                    if (latestVerNum != null) {
                        if (latestVerNum > 4.0) {
                            var changelogText = ""
                            try {
                                val cgUrl = java.net.URL("https://techambient.github.io/Ambient-Calculator/version_cg.txt")
                                val cgConn = cgUrl.openConnection() as java.net.HttpURLConnection
                                cgConn.connectTimeout = 4000
                                cgConn.readTimeout = 4000
                                if (cgConn.responseCode == 200) {
                                    changelogText = cgConn.inputStream.bufferedReader().use { it.readText() }.trim()
                                }
                                cgConn.disconnect()
                            } catch (e: Exception) {
                                changelogText = "New features and improvements available."
                            }

                            val info = UpdateInfo(latestVersion = versionText, changelog = changelogText)
                            launch(Dispatchers.Main) {
                                updateInfo = info
                            }
                        } else {
                            launch(Dispatchers.Main) {
                                android.widget.Toast.makeText(context.applicationContext, "You're up to date", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                conn.disconnect()
            } catch (e: Exception) {
                // If unreachable or timed out, just simply ignore this action
            }
        }
    }

    fun dismissUpdateDialog() {
        updateInfo = null
    }

    private fun isOperator(char: Char): Boolean {
        return char in "+-*/^%"
    }
}

data class HistoryItem(
    val expression: String,
    val result: String,
    val timestamp: Long = System.currentTimeMillis()
)

sealed class CalculatorAction {
    data class Number(val number: Int) : CalculatorAction()
    data class Operator(val operator: String) : CalculatorAction()
    object Clear : CalculatorAction()
    object ClearEntry : CalculatorAction()
    object Backspace : CalculatorAction()
    object Decimal : CalculatorAction()
    object Calculate : CalculatorAction()
    object ToggleMode : CalculatorAction()
    data class Function(val function: String) : CalculatorAction()
    data class Constant(val constant: String) : CalculatorAction()
    object Sign : CalculatorAction()
    object ClearHistory : CalculatorAction()
    data class SelectHistory(val item: HistoryItem) : CalculatorAction()
    data class DeleteHistoryItem(val item: HistoryItem) : CalculatorAction()
    object ToggleBusinessMode : CalculatorAction()
    object ToggleAmoledMode : CalculatorAction()
    object ToggleIncognitoMode : CalculatorAction()
    object ToggleHaptic : CalculatorAction()
    object ToggleAutoCopy : CalculatorAction()
    object ToggleKeepAwake : CalculatorAction()
    object ToggleGradientBackground : CalculatorAction()
    object Undo : CalculatorAction()
    object Redo : CalculatorAction()
    data class MoveCursor(val position: Int) : CalculatorAction()
}

class ExpressionEvaluator(private val expression: String, private val isBusinessMode: Boolean = false) {
    private var pos = -1
    private var ch = 0
    private var lastWasPercent = false

    private fun nextChar() {
        ch = if (++pos < expression.length) expression[pos].toInt() else -1
    }

    private fun eat(charToEat: Int): Boolean {
        while (ch == ' '.toInt()) nextChar()
        if (ch == charToEat) {
            nextChar()
            return true
        }
        return false
    }

    fun evaluate(): Double {
        if (expression.isBlank()) return 0.0
        
        val openCount = expression.count { it == '(' }
        val closeCount = expression.count { it == ')' }
        if (openCount > closeCount) {
            throw SyntaxErrorException("Missing closing bracket ')'")
        } else if (closeCount > openCount) {
            throw SyntaxErrorException("Unmatched closing bracket ')'")
        }

        val trimmed = expression.trimEnd()
        if (trimmed.isNotEmpty() && trimmed.last() in listOf('+', '-', '*', '/', '^')) {
            throw SyntaxErrorException("Incomplete expression")
        }

        nextChar()
        val x = parseExpression()
        if (pos < expression.length) throw SyntaxErrorException("Unexpected '${ch.toChar()}'")
        if (x.isNaN()) throw SyntaxErrorException("Domain error")
        if (x.isInfinite()) throw SyntaxErrorException("Cannot divide by zero")
        return x
    }

    private fun parseExpression(): Double {
        var x = parseTerm()
        while (true) {
            if (eat('+'.toInt())) {
                lastWasPercent = false
                val y = parseTerm()
                if (isBusinessMode && lastWasPercent) {
                    x += x * y 
                } else {
                    x += y
                }
            } else if (eat('-'.toInt())) {
                lastWasPercent = false
                val y = parseTerm()
                if (isBusinessMode && lastWasPercent) {
                    x -= x * y
                } else {
                    x -= y
                }
            } else return x
        }
    }

    private fun parseTerm(): Double {
        var x = parseFactor()
        while (true) {
            if (eat('*'.toInt())) {
                lastWasPercent = false
                x *= parseFactor()
            } else if (eat('/'.toInt())) {
                lastWasPercent = false
                val divisor = parseFactor()
                if (divisor == 0.0) {
                    throw SyntaxErrorException("Cannot divide by zero")
                }
                x /= divisor
            } else return x
        }
    }

    private fun parseFactor(): Double {
        if (eat('+'.toInt())) return parseFactor()
        if (eat('-'.toInt())) return -parseFactor()

        var x: Double
        val startPos = this.pos
        if (eat('('.toInt())) {
            x = parseExpression()
            if (!eat(')'.toInt())) {
                throw SyntaxErrorException("Missing closing bracket ')'")
            }
        } else if ((ch >= '0'.toInt() && ch <= '9'.toInt()) || ch == '.'.toInt()) {
            while ((ch >= '0'.toInt() && ch <= '9'.toInt()) || ch == '.'.toInt()) nextChar()
            val numStr = expression.substring(startPos, this.pos)
            try {
                x = numStr.toDouble()
            } catch (e: Exception) {
                throw SyntaxErrorException("Invalid number format '$numStr'")
            }
        } else if (ch >= 'a'.toInt() && ch <= 'z'.toInt() || ch == 'π'.toInt() || ch == 'e'.toInt()) {
            while (ch >= 'a'.toInt() && ch <= 'z'.toInt() || ch == 'π'.toInt() || ch == 'e'.toInt()) nextChar()
            val func = expression.substring(startPos, this.pos)
            if (func == "π") {
                x = PI
            } else if (func == "e") {
                x = E
            } else {
                x = parseFactor()
                x = when (func) {
                    "sin" -> sin(Math.toRadians(x))
                    "cos" -> cos(Math.toRadians(x))
                    "tan" -> tan(Math.toRadians(x))
                    "log" -> {
                        if (x <= 0) throw SyntaxErrorException("Logarithm of non-positive number")
                        log10(x)
                    }
                    "ln" -> {
                        if (x <= 0) throw SyntaxErrorException("Logarithm of non-positive number")
                        ln(x)
                    }
                    "sqrt" -> {
                        if (x < 0) throw SyntaxErrorException("Square root of negative number")
                        sqrt(x)
                    }
                    else -> throw SyntaxErrorException("Unknown function '$func'")
                }
            }
        } else {
            throw SyntaxErrorException("Unexpected character '${ch.toChar()}'")
        }

        if (eat('^'.toInt())) x = x.pow(parseFactor())
        if (eat('%'.toInt())) {
            x = x / 100.0
            lastWasPercent = true
        }

        return x
    }
}
