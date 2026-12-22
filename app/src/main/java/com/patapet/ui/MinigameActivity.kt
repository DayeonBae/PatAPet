package com.patapet.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.patapet.data.GameRepository
import com.patapet.databinding.ActivityMinigameBinding
import com.patapet.logic.PetActions
import java.text.NumberFormat

// 미니게임 고르기 화면
class MinigameActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMinigameBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMinigameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.cardRps.setOnClickListener { openWithPet(RpsActivity::class.java) }
        binding.cardMemory.setOnClickListener { startActivity(Intent(this, MemoryActivity::class.java)) }
        binding.cardCatch.setOnClickListener { openWithPet(CatchActivity::class.java) }
        binding.cardSimon.setOnClickListener { openWithPet(SimonActivity::class.java) }
    }

    override fun onResume() {
        super.onResume()
        // 게임에서 돌아오면 골드/펫 다시 표시
        val state = GameRepository.get(this)
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"
        state.pet?.let { pet ->
            binding.ivPet.setImageResource(pet.type.imageFor(pet.stage))
            binding.tvSpeech.text = if (pet.sleeping) "쿨쿨… (메모리 게임만 할 수 있어요)" else "뭐 하고 놀까?"
        }
    }

    // 펫과 하는 게임은 깨어 있을 때만
    private fun openWithPet(cls: Class<*>) {
        if (GameRepository.get(this).pet?.sleeping == true) {
            binding.tvSpeech.text = PetActions.SLEEPING_MSG
            return
        }
        startActivity(Intent(this, cls))
    }
}
