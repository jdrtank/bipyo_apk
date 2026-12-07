package kr.co.freshcodecalculator

import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var codeInput: EditText
    private lateinit var yearInput: EditText
    private lateinit var resultArea: LinearLayout
    private val koreanDate = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)
    private val weekdayMap = mapOf(
        "신" to DayOfWeek.MONDAY,
        "선" to DayOfWeek.TUESDAY,
        "한" to DayOfWeek.WEDNESDAY,
        "홈" to DayOfWeek.THURSDAY,
        "플" to DayOfWeek.FRIDAY,
        "러" to DayOfWeek.SATURDAY,
        "스" to DayOfWeek.SUNDAY
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        calculate()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(28))
            setBackgroundColor(Color.rgb(247, 248, 250))
        }
        scroll.addView(page)
        setContentView(scroll)

        page.addView(text("신선식품 비표 계산기", 25, Color.rgb(28, 35, 45), true))
        page.addView(text("비표를 입력하면 할인 시작일과 폐기일을 계산합니다.", 14, Color.DKGRAY).apply {
            setPadding(0, dp(7), 0, dp(20))
        })

        page.addView(text("비표", 14, Color.DKGRAY, true))
        codeInput = EditText(this).apply {
            hint = "예: 신5_W49"
            textSize = 20f
            singleLine = true
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setText("신5_W49")
            imeOptions = EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    calculate()
                    true
                } else false
            }
            background = rounded(Color.WHITE, Color.rgb(210, 216, 224))
        }
        page.addView(codeInput, matchWrap())

        page.addView(text("주차 연도 (선택사항)", 14, Color.DKGRAY, true).apply {
            setPadding(0, dp(16), 0, dp(5))
        })
        yearInput = EditText(this).apply {
            hint = "비워두면 현재 ISO 주차 연도 사용"
            textSize = 16f
            singleLine = true
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = rounded(Color.WHITE, Color.rgb(210, 216, 224))
        }
        page.addView(yearInput, matchWrap())

        val button = Button(this).apply {
            text = "날짜 계산하기"
            textSize = 16f
            isAllCaps = false
            setOnClickListener { calculate() }
        }
        val buttonParams = matchWrap()
        buttonParams.topMargin = dp(14)
        page.addView(button, buttonParams)

        resultArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(20), 0, 0)
        }
        page.addView(resultArea)

        val help = text(
            "요일 코드: 신=월 · 선=화 · 한=수 · 홈=목 · 플=금 · 러=토 · 스=일\\n" +
            "숫자는 입고일을 1일차로 포함해 계산합니다. 할인은 폐기일 2일 전부터입니다.",
            13, Color.rgb(95, 103, 114)
        )
        help.setPadding(0, dp(22), 0, 0)
        page.addView(help)
    }

    private fun calculate() {
        resultArea.removeAllViews()
        val raw = codeInput.text.toString().trim().uppercase(Locale.ROOT).replace(" ", "")
        val match = Regex("^(신|선|한|홈|플|러|스)([0-9]{1,2})_?W([0-9]{1,2})$")
            .matchEntire(raw)

        if (match == null) {
            showError("비표 형식을 확인해 주세요. 예: 신5_W49")
            return
        }

        val prefix = match.groupValues[1]
        val days = match.groupValues[2].toInt()
        val week = match.groupValues[3].toInt()
        if (days !in 1..99 || week !in 1..53) {
            showError("일수는 1~99, 주차는 1~53 범위로 입력해 주세요.")
            return
        }

        val today = LocalDate.now()
        val weekYear = if (yearInput.text.toString().trim().isEmpty()) {
            today.get(WeekFields.ISO.weekBasedYear())
        } else {
            yearInput.text.toString().trim().toIntOrNull()
                ?: run { showError("주차 연도를 숫자로 입력해 주세요."); return }
        }

        val received = try {
            LocalDate.of(weekYear, 1, 4)
                .with(WeekFields.ISO.weekOfWeekBasedYear(), week.toLong())
                .with(WeekFields.ISO.dayOfWeek(), weekdayMap.getValue(prefix).value.toLong())
        } catch (_: Exception) {
            null
        }

        if (received == null ||
            received.get(WeekFields.ISO.weekBasedYear()) != weekYear ||
            received.get(WeekFields.ISO.weekOfWeekBasedYear()) != week) {
            showError("${weekYear}년에는 W${week} 주차가 올바르지 않습니다.")
            return
        }

        // B 방식: 입고일이 1일차이므로 유효기간 N일은 입고일 + (N-1)일
        val expiry = received.plusDays((days - 1).toLong())
        val discount = expiry.minusDays(2)

        addDateRow("오늘", today, Color.rgb(60, 70, 84))
        addDateRow("입고일", received, Color.rgb(35, 92, 150))
        addDateRow("할인 시작일", discount, Color.rgb(190, 112, 0))
        addDateRow("폐기 예정일", expiry, Color.rgb(190, 55, 55))

        val status = when {
            today.isBefore(discount) -> "할인 시작 전입니다."
            today.isBefore(expiry) -> "할인 기간입니다. 할인 판매를 확인하세요."
            today.isEqual(expiry) -> "오늘은 폐기 예정일입니다."
            else -> "폐기 예정일이 지났습니다. 상품 상태와 폐기 여부를 확인하세요."
        }
        val statusColor = when {
            today.isBefore(discount) -> Color.rgb(35, 112, 75)
            today.isBefore(expiry) -> Color.rgb(180, 105, 0)
            else -> Color.rgb(180, 45, 45)
        }
        val statusBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(Color.WHITE, statusColor)
        }
        statusBox.addView(text("오늘 상태", 13, statusColor, true))
        statusBox.addView(text(status, 17, Color.rgb(35, 42, 52), true).apply {
            setPadding(0, dp(7), 0, 0)
        })
        val p = matchWrap()
        p.topMargin = dp(12)
        resultArea.addView(statusBox, p)
    }

    private fun addDateRow(label: String, date: LocalDate, color: Int) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(Color.WHITE, Color.rgb(228, 232, 238))
        }
        card.addView(text(label, 13, color, true))
        card.addView(text(date.format(koreanDate), 19, Color.rgb(35, 42, 52), true).apply {
            setPadding(0, dp(4), 0, 0)
        })
        val params = matchWrap()
        params.topMargin = dp(8)
        resultArea.addView(card, params)
    }

    private fun showError(message: String) {
        resultArea.addView(text(message, 15, Color.rgb(190, 45, 45), true).apply {
            setPadding(0, dp(12), 0, 0)
        })
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun rounded(fill: Int, stroke: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
