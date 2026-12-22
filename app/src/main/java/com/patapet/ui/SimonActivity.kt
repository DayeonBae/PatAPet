package com.patapet.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.databinding.ActivitySimonBinding
import com.patapet.logic.PetActions
import com.patapet.logic.StatEngine
import java.text.NumberFormat

// 미니게임: 따라 하기 (펫이 보여준 동작 순서를 기억해서 똑같이 누르기)
class SimonActivity : AppCompatActivity() {

    // 동작 종류
    enum class Move(val label: String) { SIT("앉아!"), PAW("손!"), JUMP("점프!"), SPIN("빙글!") }

    private enum class Phase { IDLE, SHOW, INPUT }

    companion object {
        const val GOLD_PER_ROUND = 15
        const val MAX_GOLD = 300
    }

    private lateinit var binding: ActivitySimonBinding
    private lateinit var state: GameState
    private lateinit var petAnimator: PetAnimator
    private val handler = Handler(Looper.getMainLooper())

    private val sequence = mutableListOf<Move>()
    private var inputIndex = 0
    private var phase = Phase.IDLE
    private var best = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySimonBinding.inflate(layoutInflater)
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

        binding.btnSit.setOnClickListener { onPress(Move.SIT) }
        binding.btnPaw.setOnClickListener { onPress(Move.PAW) }
        binding.btnJump.setOnClickListener { onPress(Move.JUMP) }
        binding.btnSpin.setOnClickListener { onPress(Move.SPIN) }
        binding.btnStart.setOnClickListener { startGame() }

        setButtonsEnabled(false)
        updateHud()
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

    // 게임 시작
    private fun startGame() {
        sequence.clear()
        binding.btnStart.visibility = View.GONE
        nextRound()
    }

    // 다음 라운드: 동작 하나 추가 후 처음부터 보여주기
    private fun nextRound() {
        sequence += Move.values().random()
        inputIndex = 0
        phase = Phase.SHOW
        setButtonsEnabled(false)
        binding.tvStatus.text = "잘 보세요! 👀"
        updateHud()

        val gap = (900L - sequence.size * 30L).coerceAtLeast(550L)
        sequence.forEachIndexed { i, move ->
            handler.postDelayed({ perform(move, highlight = true) }, 600L + i * gap)
        }
        handler.postDelayed({
            phase = Phase.INPUT
            setButtonsEnabled(true)
            binding.tvSpeech.text = "이제 따라 해봐!"
            binding.tvStatus.text = "따라 해보세요! (0/${sequence.size})"
        }, 600L + sequence.size * gap)
    }

    // 버튼 눌렀을 때 순서 확인
    private fun onPress(move: Move) {
        if (phase != Phase.INPUT) return
        perform(move, highlight = false)
        if (move != sequence[inputIndex]) {
            gameOver()
            return
        }
        inputIndex++
        binding.tvStatus.text = "따라 해보세요! ($inputIndex/${sequence.size})"
        if (inputIndex == sequence.size) {
            phase = Phase.SHOW
            setButtonsEnabled(false)
            best = maxOf(best, sequence.size)
            binding.tvStatus.text = "잘했어요! 🎉"
            binding.tvSpeech.text = listOf("최고야!", "완벽해!", "대단한데?").random()
            handler.postDelayed({ nextRound() }, 1100)
        }
    }

    // 펫이 동작하기 (+ 버튼 반짝)
    private fun perform(move: Move, highlight: Boolean) {
        binding.tvSpeech.text = move.label
        when (move) {
            Move.SIT -> petAnimator.sit()
            Move.PAW -> petAnimator.paw()
            Move.JUMP -> petAnimator.happy()
            Move.SPIN -> petAnimator.spin()
        }
        if (highlight) {
            val b = buttonFor(move)
            b.animate().scaleX(1.1f).scaleY(1.1f).setDuration(150).withEndAction {
                b.animate().scaleX(1f).scaleY(1f).setDuration(200).start()
            }.start()
        }
    }

    private fun buttonFor(move: Move): View = when (move) {
        Move.SIT -> binding.btnSit
        Move.PAW -> binding.btnPaw
        Move.JUMP -> binding.btnJump
        Move.SPIN -> binding.btnSpin
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        listOf(binding.btnSit, binding.btnPaw, binding.btnJump, binding.btnSpin).forEach {
            it.isEnabled = enabled
            it.alpha = if (enabled) 1f else 0.6f
        }
    }

    // 틀렸을 때: 성공한 라운드 수만큼 보상 (골드 + 행복도)
    private fun gameOver() {
        phase = Phase.IDLE
        handler.removeCallbacksAndMessages(null)
        setButtonsEnabled(false)
        petAnimator.shake()
        binding.tvSpeech.text = "어라? 그게 아닌데…"

        val cleared = sequence.size - 1
        val gold = (cleared * GOLD_PER_ROUND).coerceAtMost(MAX_GOLD)
        state.gold += gold
        state.pet?.let {
            it.happiness += (cleared * 2).coerceAtMost(15)
            it.fatigue += 3
            it.clampStats()
        }
        GameRepository.save(this)
        updateHud()

        AlertDialog.Builder(this)
            .setTitle("아쉬워요!")
            .setMessage("${cleared}단계까지 성공했어요.\n보상: ${gold}G, 행복도 +${(cleared * 2).coerceAtMost(15)}")
            .setPositiveButton("한 판 더") { _, _ -> startGame() }
            .setNegativeButton("그만하기") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    // 라운드, 골드 표시
    private fun updateHud() {
        binding.tvRound.text = "단계 ${sequence.size} · 최고 $best"
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"
    }
}
