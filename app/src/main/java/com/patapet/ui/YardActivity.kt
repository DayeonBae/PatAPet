package com.patapet.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.patapet.R
import com.patapet.data.GameConfig
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.data.ShopCatalog
import com.patapet.databinding.ActivityYardBinding
import com.patapet.logic.PetActions
import com.patapet.logic.StatEngine
import com.patapet.logic.TimeUtil
import java.text.NumberFormat
import kotlin.math.sin
import kotlin.random.Random

// 마당: 공놀이, 잔디 터치로 이동(상하좌우/대각선), 낮/밤 배경
class YardActivity : AppCompatActivity() {
    private lateinit var binding: ActivityYardBinding
    private lateinit var state: GameState
    private lateinit var petAnimator: PetAnimator
    private val handler = Handler(Looper.getMainLooper())

    private var isDay = true
    private var busy = false
    private var touchX = 0f
    private var touchY = 0f
    private var lastPat = 0L

    private val hideSpeech = Runnable { binding.tvSpeech.visibility = View.INVISIBLE }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityYardBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = GameRepository.get(this)

        StatEngine.update(state)
        val pet = state.pet
        if (pet == null) { finish(); return }
        if (pet.sleeping) {
            Toast.makeText(this, PetActions.SLEEPING_MSG, Toast.LENGTH_SHORT).show()
            finish(); return
        }

        binding.btnBack.setOnClickListener { finish() }
        petAnimator = PetAnimator(binding.petContainer, binding.ivPet, listOf(binding.tvSpeech)) {
            binding.stage.width * 0.3f
        }
        petAnimator.setPet(pet.type.imageFor(pet.stage), pet.type.blinkImageFor(this, pet.stage))
        petAnimator.roamYRange = { grassRange() }
        petAnimator.depthScale = { y -> depthScaleFor(y) }

        val placed = state.placedFurniture
        binding.ivHouse.visibility = if (ShopCatalog.YARD_HOUSE in placed) View.VISIBLE else View.GONE
        binding.ivSlide.visibility = if (ShopCatalog.YARD_SLIDE in placed) View.VISIBLE else View.GONE
        binding.ivFlowers.visibility = if (ShopCatalog.YARD_FLOWERS in placed) View.VISIBLE else View.GONE
        binding.ivLamp.visibility = if (ShopCatalog.YARD_LAMP in placed) View.VISIBLE else View.GONE

        applyDayNight()

        binding.petContainer.setOnClickListener {
            if (busy) return@setOnClickListener
            val now = System.currentTimeMillis()
            if (now - lastPat < GameConfig.PAT_COOLDOWN_MS) return@setOnClickListener
            lastPat = now
            val r = PetActions.pat(state)
            speak(r.message)
            if (r.success) petAnimator.happy()
        }

        binding.stage.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) { touchX = e.x; touchY = e.y }
            false
        }
        binding.stage.setOnClickListener {
            if (busy) return@setOnClickListener
            val limit = binding.stage.width * 0.38f
            val dx = (touchX - binding.stage.width / 2f).coerceIn(-limit, limit)
            val dy = (touchY - binding.petContainer.bottom).coerceIn(grassRange())
            petAnimator.walkTo(dx, dy, fast = true)
        }
        binding.btnThrow.setOnClickListener { throwBall() }
        updateGold()
    }

    override fun onResume() {
        super.onResume()
        if (!::petAnimator.isInitialized) return
        applyDayNight()
        petAnimator.start()
    }

    override fun onPause() {
        super.onPause()
        if (::petAnimator.isInitialized) petAnimator.stop()
        GameRepository.save(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    // 낮/밤 배경과 밝기
    private fun applyDayNight() {
        isDay = TimeUtil.isDay()
        val hasLamp = ShopCatalog.YARD_LAMP in state.placedFurniture
        binding.ivYardBg.setImageResource(if (isDay) R.drawable.bg_yard_day else R.drawable.bg_yard_night)
        binding.viewDark.alpha = when {
            isDay -> 0f
            hasLamp -> 0.08f
            else -> 0.3f
        }
        binding.tvInfo.text = when {
            isDay -> "☀ 낮이에요! 공놀이하기 좋은 날씨예요.\n잔디를 누르면 그쪽으로 뛰어가요."
            hasLamp -> "🌙 밤이지만 정원 가로등 덕분에 밝아요."
            else -> "🌙 밤이라 어두워요. 놀이 효과가 절반이에요.\n(상점 > 마당에서 정원 가로등을 사보세요)"
        }
    }

    // 공 던지기 → 펫이 물어오기
    private fun throwBall() {
        if (busy) return
        val r = PetActions.play(state, isDay)
        if (!r.success) { speak(r.message, 2500); return }
        GameRepository.save(this)
        updateGold()

        busy = true
        petAnimator.autoMove = false
        val stage = binding.stage
        val ball = binding.ivBall
        val limit = stage.width * 0.38f
        val target = ((Random.nextFloat() * 2 - 1) * limit).let {
            if (kotlin.math.abs(it - binding.petContainer.translationX) < stage.width * 0.15f) -it else it
        }
        val range = grassRange()
        val targetY = range.start + Random.nextFloat() * (range.endInclusive - range.start)

        val startX = stage.width / 2f - ball.width / 2f
        val startY = stage.height - ball.height * 1.5f
        val endX = stage.width / 2f + target - ball.width / 2f
        val endY = binding.petContainer.bottom + targetY - ball.height.toFloat()
        val arc = stage.height * 0.35f

        ball.visibility = View.VISIBLE
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 750
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                ball.x = startX + (endX - startX) * t
                ball.y = startY + (endY - startY) * t - arc * sin(t * Math.PI).toFloat()
                ball.rotation = 720f * t
            }
            start()
        }
        handler.postDelayed({
            speak("기다려~!", 1200)
            petAnimator.walkTo(target, targetY, fast = true) {
                ball.visibility = View.INVISIBLE
                petAnimator.happy()
                speak(r.message, 2200)
                handler.postDelayed({
                    petAnimator.walkTo(0f, 0f) {
                        busy = false
                        petAnimator.autoMove = true
                    }
                }, 700)
            }
        }, 750)
    }

    // 잔디에서 위아래로 갈 수 있는 범위 (처음 위치 기준)
    private fun grassRange(): ClosedFloatingPointRange<Float> {
        val w = binding.stage.width.toFloat()
        val h = binding.stage.height.toFloat()
        if (w == 0f || h == 0f) return 0f..0f
        val density = resources.displayMetrics.density
        // 배경 그림(720x1100)에서 잔디는 y=670 부터
        val scale = maxOf(w / 720f, h / 1100f)
        val grassTop = (h - 1100f * scale) / 2f + 670f * scale
        val home = binding.petContainer.bottom.toFloat()
        val up = (grassTop + 16 * density - home).coerceAtMost(0f)
        val down = (h - 8 * density - home).coerceAtLeast(0f)
        return up..down
    }

    // 멀리(위) 갈수록 작게, 가까이(아래) 올수록 크게
    private fun depthScaleFor(y: Float): Float {
        val r = grassRange()
        return when {
            y < 0f && r.start < 0f -> 1f - 0.35f * (y / r.start)
            y > 0f && r.endInclusive > 0f -> 1f + 0.1f * (y / r.endInclusive)
            else -> 1f
        }
    }

    // 골드 표시
    private fun updateGold() {
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"
    }

    // 말풍선
    private fun speak(text: String, duration: Long = 1800) {
        if (text.isBlank()) return
        binding.tvSpeech.text = text
        binding.tvSpeech.visibility = View.VISIBLE
        handler.removeCallbacks(hideSpeech)
        handler.postDelayed(hideSpeech, duration)
    }
}
