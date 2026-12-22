package com.patapet.ui

import android.annotation.SuppressLint
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.patapet.R
import com.patapet.data.GameConfig
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.data.ShopCatalog
import com.patapet.databinding.ActivityBathBinding
import com.patapet.logic.PetActions
import com.patapet.logic.StatEngine
import java.text.NumberFormat
import kotlin.math.hypot
import kotlin.random.Random

// 욕실: 문질러서 거품 내고 헹구기
class BathActivity : AppCompatActivity() {
    companion object {
        // 거품 최대 개수
        const val MAX_BUBBLES = 45

        // 거품 100% 까지 문지를 양
        const val RUB_WIDTHS_FOR_FULL = 6f
    }

    private lateinit var binding: ActivityBathBinding
    private lateinit var state: GameState
    private lateinit var petAnimator: PetAnimator
    private val handler = Handler(Looper.getMainLooper())

    private var foam = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var rinsing = false
    private val bubbles = mutableListOf<View>()
    private val density get() = resources.displayMetrics.density

    private val hideSpeech = Runnable { binding.tvSpeech.visibility = View.INVISIBLE }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBathBinding.inflate(layoutInflater)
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
        petAnimator = PetAnimator(binding.petContainer, binding.ivPet, emptyList()) { 0f }
        petAnimator.autoMove = false
        petAnimator.setPet(pet.type.imageFor(pet.stage), pet.type.blinkImageFor(this, pet.stage))

        val placed = state.placedFurniture
        binding.ivTub.visibility = if (ShopCatalog.BATH_TUB in placed) View.VISIBLE else View.GONE
        binding.ivDuck.visibility = if (ShopCatalog.BATH_DUCK in placed) View.VISIBLE else View.GONE
        binding.ivTowel.visibility = if (ShopCatalog.BATH_TOWEL in placed) View.VISIBLE else View.GONE

        binding.stage.setOnTouchListener { _, e -> onRub(e); true }
        binding.btnRinse.setOnClickListener { rinse() }

        updateUi()
        speak(if (pet.cleanliness >= 100) "이미 반짝반짝해요!" else "몸을 문질러서 거품을 내주세요!", 3000)
    }

    override fun onResume() {
        super.onResume()
        if (::petAnimator.isInitialized) petAnimator.start()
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

    // 펫 영역
    private fun petRect(): RectF {
        val c = binding.petContainer

        return RectF(
            c.left + c.translationX, c.top + c.height * 0.25f,
            c.right + c.translationX, c.bottom.toFloat()
        )
    }

    // 문지르면 거품 증가
    private fun onRub(e: MotionEvent) {
        if (rinsing) return
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX = e.x; lastY = e.y }
            MotionEvent.ACTION_MOVE -> {
                val rect = petRect()
                val dist = hypot(e.x - lastX, e.y - lastY)
                lastX = e.x; lastY = e.y
                if (!rect.contains(e.x, e.y) || foam >= 100f) return

                foam = (foam + dist / (rect.width() * RUB_WIDTHS_FOR_FULL) * 100f).coerceAtMost(100f)
                if (bubbles.size < MAX_BUBBLES && Random.nextFloat() < dist / (30 * density)) {
                    addBubble(e.x, e.y)
                }
                if (Random.nextInt(60) == 0) speak(listOf("간지러워~", "히히", "뽀글뽀글!").random())
                updateUi()
                if (foam >= 100f) speak("거품 가득! 이제 물로 헹궈주세요", 2500)
            }
        }
    }

    // 거품 그리기
    private fun addBubble(x: Float, y: Float) {
        val size = ((22 + Random.nextInt(24)) * density).toInt()
        val iv = ImageView(this).apply {
            setImageResource(R.drawable.fx_bubble)
            layoutParams = FrameLayout.LayoutParams(size, size)
            translationX = x - size / 2f + Random.nextInt(-10, 10) * density
            translationY = y - size / 2f + Random.nextInt(-10, 10) * density
            scaleX = 0f; scaleY = 0f
        }
        binding.effectLayer.addView(iv)
        bubbles += iv
        iv.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
    }

    // 헹구기 = 목욕 완료
    private fun rinse() {
        if (rinsing) return
        val r = PetActions.bath(state)
        if (!r.success) { speak(r.message, 2500); return }

        rinsing = true
        binding.btnRinse.isEnabled = false
        showerDrops()
        handler.postDelayed({
            bubbles.forEach { b ->
                b.animate().alpha(0f).translationYBy(30 * density).setDuration(400)
                    .withEndAction { binding.effectLayer.removeView(b) }.start()
            }
            bubbles.clear()
            petAnimator.shake()
            speak(r.message, 2500)
            foam = 0f
            rinsing = false
            updateUi()
            GameRepository.save(this)
        }, 1300)
    }

    // 물방울 효과
    private fun showerDrops() {
        val rect = petRect()
        val startY = binding.stage.height * 0.12f
        repeat(30) { i ->
            handler.postDelayed({
                val w = (12 * density).toInt()
                val drop = ImageView(this).apply {
                    setImageResource(R.drawable.fx_drop)
                    layoutParams = FrameLayout.LayoutParams(w, (w * 1.5f).toInt())
                    translationX = rect.left + Random.nextFloat() * rect.width()
                    translationY = startY
                }
                binding.effectLayer.addView(drop)
                drop.animate()
                    .translationY(rect.top + Random.nextFloat() * rect.height())
                    .alpha(0.2f)
                    .setDuration(500)
                    .withEndAction { binding.effectLayer.removeView(drop) }
                    .start()
            }, i * 35L)
        }
    }

    // 거품 %, 버튼, 안내 문구
    private fun updateUi() {
        val fmt = NumberFormat.getInstance()
        binding.tvGold.text = "${fmt.format(state.gold)}G"
        binding.pbFoam.progress = foam.toInt()
        binding.tvFoam.text = "${foam.toInt()}%"
        binding.btnRinse.isEnabled = foam >= 100f && !rinsing
        binding.btnRinse.text = "🚿 물로 헹구기 (${GameConfig.BATH_COST}G)"

        val shampoo = state.itemCount(ShopCatalog.SHAMPOO)
        val extras = mutableListOf<String>()
        val placed = state.placedFurniture
        if (ShopCatalog.BATH_TUB in placed) extras += "욕조 청결+30"
        if (ShopCatalog.BATH_DUCK in placed) extras += "러버덕 행복+10"
        if (ShopCatalog.BATH_TOWEL in placed) extras += "수건 피로-10"
        binding.tvInfo.text = buildString {
            append("향기 샴푸 ${shampoo}개 (있으면 자동 사용)")
            if (extras.isNotEmpty()) append("\n욕실 가구 효과: ${extras.joinToString(", ")}")
            else append("\n상점 > 욕실에서 욕조·러버덕·수건을 살 수 있어요")
        }
    }

    // 말풍선
    private fun speak(text: String, duration: Long = 1800) {
        binding.tvSpeech.text = text
        binding.tvSpeech.visibility = View.VISIBLE
        handler.removeCallbacks(hideSpeech)
        handler.postDelayed(hideSpeech, duration)
    }
}
