package com.patapet.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.patapet.R
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.databinding.ActivityRpsBinding
import com.patapet.logic.StatEngine
import java.text.NumberFormat

// 가위바위보 베팅 (이기면 3배, 비기면 반환, 지면 잃음)
class RpsActivity : AppCompatActivity() {
    // 가위/바위/보
    enum class Hand(val label: String, val image: Int) {
        SCISSORS("가위", R.drawable.rps_scissors),
        ROCK("바위", R.drawable.rps_rock),
        PAPER("보", R.drawable.rps_paper);

        // 이기는지
        fun beats(other: Hand) =
            (this == SCISSORS && other == PAPER) ||
                (this == ROCK && other == SCISSORS) ||
                (this == PAPER && other == ROCK)
    }

    companion object {
        const val WIN_MULTIPLIER = 3
        const val MIN_BET = 10
        const val BET_STEP = 10
        const val DEFAULT_BET = 50
    }

    private lateinit var binding: ActivityRpsBinding
    private lateinit var state: GameState
    private val handler = Handler(Looper.getMainLooper())
    private var busy = false
    private var bet = DEFAULT_BET
    private var wins = 0
    private var losses = 0
    private var draws = 0
    private var profit = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRpsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = GameRepository.get(this)

        StatEngine.update(state)
        val pet = state.pet
        if (pet == null) { finish(); return }
        if (pet.sleeping) {
            Toast.makeText(this, "${pet.name}이(가) 자고 있어요. 깨운 뒤에 놀아요!", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.ivPet.setImageResource(pet.type.imageFor(pet.stage))
        binding.tvPetLabel.text = pet.name

        binding.btnBetMinus.setOnClickListener { changeBet(bet - BET_STEP) }
        binding.btnBetPlus.setOnClickListener { changeBet(bet + BET_STEP) }
        binding.btnBetMax.setOnClickListener { changeBet(state.gold) }

        binding.btnScissors.setOnClickListener { play(Hand.SCISSORS) }
        binding.btnRock.setOnClickListener { play(Hand.ROCK) }
        binding.btnPaper.setOnClickListener { play(Hand.PAPER) }

        changeBet(bet)
        updateHeader()
    }

    // 베팅 금액 변경
    private fun changeBet(value: Int) {
        if (busy) return
        val max = state.gold.coerceAtLeast(MIN_BET)
        bet = value.coerceIn(MIN_BET, max)
        binding.tvBet.text = "${NumberFormat.getInstance().format(bet)}G"
    }

    // 베팅하고 내기
    private fun play(mine: Hand) {
        if (busy) return
        if (state.gold < MIN_BET) {
            Toast.makeText(this, "골드가 부족해요. 메모리 게임으로 벌어 와요!", Toast.LENGTH_SHORT).show()
            return
        }
        if (bet > state.gold) changeBet(state.gold)

        busy = true
        state.gold -= bet
        updateHeader()
        binding.ivMyHand.setImageResource(mine.image)
        binding.tvResult.text = ""

        val calls = listOf("가위…", "바위…", "보!")
        calls.forEachIndexed { i, text ->
            handler.postDelayed({
                binding.tvSpeech.text = text
                binding.ivPetHand.setImageResource(Hand.values()[i].image)
                binding.ivPet.animate().translationY(-12f * resources.displayMetrics.density).setDuration(110)
                    .withEndAction { binding.ivPet.animate().translationY(0f).setDuration(110).start() }.start()
            }, i * 280L)
        }
        handler.postDelayed({ reveal(mine) }, calls.size * 280L)
    }

    // 결과 확인 및 정산
    private fun reveal(mine: Hand) {
        val petHand = Hand.values().random()
        binding.ivPetHand.setImageResource(petHand.image)
        val pet = state.pet ?: return
        val fmt = NumberFormat.getInstance()

        when {
            mine == petHand -> {
                draws++
                state.gold += bet
                binding.tvResult.text = "비겼어요! ${fmt.format(bet)}G 돌려받음"
                binding.tvSpeech.text = "똑같다! 한 번 더!"
            }
            mine.beats(petHand) -> {
                wins++
                val payout = bet * WIN_MULTIPLIER
                state.gold += payout
                profit += payout - bet
                binding.tvResult.text = "이겼어요! +${fmt.format(payout)}G"
                binding.tvSpeech.text = listOf("으앙 졌다…", "다음엔 안 질 거야!", "잘하는데?").random()
            }
            else -> {
                losses++
                profit -= bet
                binding.tvResult.text = "졌어요… -${fmt.format(bet)}G"
                binding.tvSpeech.text = listOf("내가 이겼다!", "헤헤 또 하자!", "나 잘하지?").random()
            }
        }

        pet.happiness += 2
        pet.fatigue += 1
        pet.clampStats()
        GameRepository.save(this)

        busy = false
        if (bet > state.gold) changeBet(state.gold)
        updateHeader()
    }

    // 골드, 전적 표시
    private fun updateHeader() {
        val fmt = NumberFormat.getInstance()
        binding.tvGold.text = "${fmt.format(state.gold)}G"
        val sign = if (profit >= 0) "+" else "-"
        binding.tvScore.text = "승 $wins · 무 $draws · 패 $losses   (수익 $sign${fmt.format(kotlin.math.abs(profit))}G)"
    }

    // 결과 전에 나가면 베팅 금액 돌려줌
    override fun onDestroy() {
        super.onDestroy()

        if (busy) {
            state.gold += bet
            GameRepository.save(this)
        }
        handler.removeCallbacksAndMessages(null)
    }
}
