package com.patapet.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.GridLayout
import android.widget.ImageView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.patapet.R
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.data.PetType
import com.patapet.databinding.ActivityMemoryBinding
import java.text.NumberFormat

// 메모리 게임 (4x4 짝 맞추기)
class MemoryActivity : AppCompatActivity() {
    companion object {
        const val PAIRS = 8
        const val MAX_REWARD = 160
        const val MIN_REWARD = 20
        const val PENALTY_PER_EXTRA_MOVE = 8
    }

    // 카드
    private data class Card(val image: Int, var faceUp: Boolean = false, var matched: Boolean = false)

    private lateinit var binding: ActivityMemoryBinding
    private lateinit var state: GameState
    private val handler = Handler(Looper.getMainLooper())

    private var cards = listOf<Card>()
    private val views = mutableListOf<ImageView>()
    private var firstIndex: Int? = null
    private var busy = false
    private var moves = 0
    private var matchedPairs = 0
    private var startTime = 0L
    private var running = false

    // 시간 표시
    private val timer = object : Runnable {
        override fun run() {
            if (!running) return
            val sec = (System.currentTimeMillis() - startTime) / 1000
            binding.tvTime.text = "시간 %d:%02d".format(sec / 60, sec % 60)
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMemoryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = GameRepository.get(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnRestart.setOnClickListener { newGame() }
        updateGold()
        newGame()
    }

    // 새 게임
    private fun newGame() {
        handler.removeCallbacksAndMessages(null)

        val faces = PetType.values().flatMap { listOf(it.imageFor(1), it.imageFor(2)) }.take(PAIRS)
        cards = (faces + faces).shuffled().map { Card(it) }
        firstIndex = null
        busy = false
        moves = 0
        matchedPairs = 0
        startTime = System.currentTimeMillis()
        running = true
        binding.tvMoves.text = "시도 0회"
        buildGrid()
        handler.post(timer)
    }

    // 카드 배치
    private fun buildGrid() {
        val grid = binding.gridCards
        grid.removeAllViews()
        views.clear()
        val margin = (4 * resources.displayMetrics.density).toInt()
        val pad = (6 * resources.displayMetrics.density).toInt()
        cards.forEachIndexed { index, _ ->
            val iv = ImageView(this).apply {
                setBackgroundResource(R.drawable.bg_card)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(pad, pad, pad, pad)
                setImageResource(R.drawable.card_back)
                contentDescription = "카드 ${index + 1}"
                setOnClickListener { onCardClick(index) }
            }
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(index / 4, 1f), GridLayout.spec(index % 4, 1f)
            ).apply {
                width = 0; height = 0
                setMargins(margin, margin, margin, margin)
            }
            grid.addView(iv, lp)
            views += iv
        }
    }

    // 카드 선택, 짝 확인
    private fun onCardClick(index: Int) {
        val card = cards[index]
        if (busy || card.faceUp || card.matched) return
        flip(index, true)

        val first = firstIndex
        if (first == null) {
            firstIndex = index
            return
        }
        firstIndex = null
        moves++
        binding.tvMoves.text = "시도 ${moves}회"

        if (cards[first].image == card.image) {
            cards[first].matched = true
            card.matched = true
            matchedPairs++
            views[first].alpha = 0.6f
            views[index].alpha = 0.6f
            if (matchedPairs == PAIRS) onClear()
        } else {
            busy = true
            handler.postDelayed({
                flip(first, false)
                flip(index, false)
                busy = false
            }, 700)
        }
    }

    // 카드 뒤집기
    private fun flip(index: Int, faceUp: Boolean) {
        val card = cards[index]
        card.faceUp = faceUp
        val iv = views[index]
        iv.animate().scaleX(0f).setDuration(90).withEndAction {
            iv.setImageResource(if (faceUp) card.image else R.drawable.card_back)
            iv.animate().scaleX(1f).setDuration(90).start()
        }.start()
    }

    // 성공 시 보상
    private fun onClear() {
        running = false
        val sec = (System.currentTimeMillis() - startTime) / 1000
        val reward = (MAX_REWARD - (moves - PAIRS) * PENALTY_PER_EXTRA_MOVE).coerceAtLeast(MIN_REWARD)
        state.gold += reward
        GameRepository.save(this)
        updateGold()
        AlertDialog.Builder(this)
            .setTitle("성공!")
            .setMessage("${moves}번 만에 ${sec}초 걸려 모두 찾았어요.\n보상: ${reward}G")
            .setPositiveButton("한 판 더") { _, _ -> newGame() }
            .setNegativeButton("그만하기") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    // 골드 표시
    private fun updateGold() {
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"
    }

    override fun onDestroy() {
        super.onDestroy()
        running = false
        handler.removeCallbacksAndMessages(null)
    }
}
