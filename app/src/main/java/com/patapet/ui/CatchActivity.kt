package com.patapet.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.patapet.R
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.databinding.ActivityCatchBinding
import com.patapet.logic.PetActions
import com.patapet.logic.StatEngine
import java.text.NumberFormat
import kotlin.random.Random

// 미니게임: 간식 받기 (펫을 좌우로 움직여 간식 받기, 양파/돌 피하기)
class CatchActivity : AppCompatActivity() {

    // 떨어지는 물건 종류 (점수, 나쁜 것 여부)
    enum class Kind(val image: Int, val points: Int, val bad: Boolean) {
        COOKIE(R.drawable.treat_cookie, 1, false),
        BONE(R.drawable.treat_bone, 2, false),
        FISH(R.drawable.treat_fish, 3, false),
        ONION(R.drawable.bad_onion, 0, true),
        ROCK(R.drawable.bad_rock, 0, true)
    }

    private class Falling(val view: ImageView, val kind: Kind, var y: Float, val speedMul: Float)

    companion object {
        const val LIVES = 3
        const val GOLD_PER_POINT = 3
        const val MAX_GOLD = 200
        const val MAX_FULLNESS = 15.0
    }

    private lateinit var binding: ActivityCatchBinding
    private lateinit var state: GameState
    private lateinit var petAnimator: PetAnimator
    private val handler = Handler(Looper.getMainLooper())

    private val items = mutableListOf<Falling>()
    private var playing = false
    private var paused = false
    private var score = 0
    private var lives = LIVES
    private var elapsed = 0f
    private var spawnTimer = 0f
    private var lastFrame = 0L
    private var targetX = 0f
    private val density get() = resources.displayMetrics.density

    // 게임 루프 (약 60fps)
    private val loop = object : Runnable {
        override fun run() {
            if (!playing || paused) return
            frame()
            handler.postDelayed(this, 16)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCatchBinding.inflate(layoutInflater)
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

        // 드래그로 펫 이동
        binding.stage.setOnTouchListener { _, e ->
            if (playing && (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE)) {
                val half = (binding.stage.width - binding.petContainer.width) / 2f
                targetX = (e.x - binding.stage.width / 2f).coerceIn(-half, half)
            }
            true
        }
        binding.btnStart.setOnClickListener { startGame() }
        updateHud()
    }

    override fun onResume() {
        super.onResume()
        if (!::petAnimator.isInitialized) return
        petAnimator.start()
        if (playing && paused) {
            paused = false
            lastFrame = SystemClock.uptimeMillis()
            handler.post(loop)
        }
    }

    override fun onPause() {
        super.onPause()
        if (!::petAnimator.isInitialized) return
        petAnimator.stop()
        if (playing) paused = true
        GameRepository.save(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    // 게임 시작
    private fun startGame() {
        items.forEach { binding.itemLayer.removeView(it.view) }
        items.clear()
        score = 0
        lives = LIVES
        elapsed = 0f
        spawnTimer = 0f
        targetX = 0f
        binding.petContainer.translationX = 0f
        binding.startPanel.visibility = View.GONE
        playing = true
        paused = false
        lastFrame = SystemClock.uptimeMillis()
        updateHud()
        handler.post(loop)
    }

    // 한 프레임: 펫 이동, 간식 생성/낙하, 충돌 확인
    private fun frame() {
        val now = SystemClock.uptimeMillis()
        val dt = ((now - lastFrame) / 1000f).coerceAtMost(0.05f)
        lastFrame = now
        elapsed += dt

        val stageH = binding.stage.height.toFloat()
        val speed = stageH * (0.32f + elapsed * 0.012f).coerceAtMost(0.9f)
        val interval = (0.9f - elapsed * 0.012f).coerceAtLeast(0.35f)

        spawnTimer += dt
        if (spawnTimer >= interval) {
            spawnTimer = 0f
            spawn()
        }

        // 펫이 손가락을 부드럽게 따라감
        val pc = binding.petContainer
        pc.translationX += (targetX - pc.translationX) * (dt * 14f).coerceAtMost(1f)

        // 펫 입 주변 영역
        val petLeft = pc.left + pc.translationX + pc.width * 0.2f
        val petRight = pc.left + pc.translationX + pc.width * 0.8f
        val mouthTop = pc.top + pc.height * 0.45f

        val iter = items.iterator()
        while (iter.hasNext()) {
            val f = iter.next()
            f.y += speed * f.speedMul * dt
            f.view.translationY = f.y
            val cx = f.view.translationX + f.view.width / 2f
            val bottom = f.y + f.view.height
            if (cx in petLeft..petRight && bottom >= mouthTop && f.y <= pc.bottom) {
                binding.itemLayer.removeView(f.view)
                iter.remove()
                onCatch(f.kind)
                if (!playing) return
            } else if (f.y > stageH) {
                binding.itemLayer.removeView(f.view)
                iter.remove()
            }
        }
    }

    // 간식/장애물 만들기 (시간이 갈수록 나쁜 것 비율 증가)
    private fun spawn() {
        val badChance = (0.18f + elapsed * 0.004f).coerceAtMost(0.4f)
        val kind = if (Random.nextFloat() < badChance) {
            if (Random.nextBoolean()) Kind.ONION else Kind.ROCK
        } else {
            val r = Random.nextInt(100)
            when {
                r < 55 -> Kind.COOKIE
                r < 85 -> Kind.BONE
                else -> Kind.FISH
            }
        }
        val size = (46 * density).toInt()
        val iv = ImageView(this).apply {
            setImageResource(kind.image)
            layoutParams = FrameLayout.LayoutParams(size, size)
            translationX = Random.nextFloat() * (binding.stage.width - size)
            translationY = -size.toFloat()
            rotation = Random.nextInt(-20, 20).toFloat()
        }
        binding.itemLayer.addView(iv)
        items += Falling(iv, kind, -size.toFloat(), 0.85f + Random.nextFloat() * 0.3f)
    }

    // 받았을 때
    private fun onCatch(kind: Kind) {
        if (kind.bad) {
            lives--
            petAnimator.shake()
            binding.viewFlash.alpha = 0.35f
            binding.viewFlash.animate().alpha(0f).setDuration(350).start()
            popText(if (kind == Kind.ONION) "양파는 싫어!" else "아야!", true)
            if (lives <= 0) gameOver()
        } else {
            score += kind.points
            popText("+${kind.points}", false)
            binding.petContainer.animate().scaleX(1.12f).scaleY(1.12f).setDuration(80).withEndAction {
                binding.petContainer.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }.start()
        }
        updateHud()
    }

    // 펫 위에 떠오르는 글자
    private fun popText(text: String, bad: Boolean) {
        val pc = binding.petContainer
        val tv = TextView(this).apply {
            this.text = text
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@CatchActivity, if (bad) R.color.stat_warn else R.color.gold))
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(pc.width, FrameLayout.LayoutParams.WRAP_CONTENT)
            translationX = pc.left + pc.translationX
            translationY = pc.top + pc.height * 0.3f
        }
        binding.itemLayer.addView(tv)
        tv.animate().translationYBy(-60 * density).alpha(0f).setDuration(700)
            .withEndAction { binding.itemLayer.removeView(tv) }.start()
    }

    // 게임 끝: 보상 (골드 + 포만감)
    private fun gameOver() {
        playing = false
        handler.removeCallbacks(loop)
        items.forEach { binding.itemLayer.removeView(it.view) }
        items.clear()

        val gold = (score * GOLD_PER_POINT).coerceAtMost(MAX_GOLD)
        val fullness = (score * 0.5).coerceAtMost(MAX_FULLNESS)
        state.gold += gold
        state.pet?.let {
            it.fullness += fullness
            it.happiness += 5
            it.fatigue += 4
            it.clampStats()
        }
        GameRepository.save(this)
        updateHud()

        AlertDialog.Builder(this)
            .setTitle("게임 끝!")
            .setMessage("점수 ${score}점\n보상: ${gold}G, 포만감 +${fullness.toInt()}")
            .setPositiveButton("한 판 더") { _, _ -> startGame() }
            .setNegativeButton("그만하기") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    // 점수, 목숨, 골드 표시
    private fun updateHud() {
        binding.tvScore.text = "점수 $score"
        binding.tvLives.text = "♥".repeat(lives.coerceAtLeast(0)) + "♡".repeat((LIVES - lives).coerceAtLeast(0))
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"
    }
}
