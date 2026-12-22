package com.patapet.ui

import android.content.Intent
import android.os.Bundle
import android.widget.GridLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.patapet.R
import com.patapet.data.GameRepository
import com.patapet.data.PetType
import com.patapet.databinding.ActivitySelectPetBinding
import com.patapet.databinding.ItemPetChoiceBinding

// 펫 고르고 이름 짓기
class SelectPetActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySelectPetBinding
    private var selected: PetType? = null
    private val cards = mutableMapOf<PetType, ItemPetChoiceBinding>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySelectPetBinding.inflate(layoutInflater)
        setContentView(binding.root)

        PetType.values().forEach { type ->
            val card = ItemPetChoiceBinding.inflate(layoutInflater, binding.gridPets, false)
            card.ivPet.setImageResource(type.imageFor(1))
            card.tvPetName.text = type.displayName
            card.root.setOnClickListener { select(type) }

            card.root.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply {
                width = 0
                val m = (6 * resources.displayMetrics.density).toInt()
                setMargins(m, m, m, m)
            }
            binding.gridPets.addView(card.root)
            cards[type] = card
        }

        val state = GameRepository.get(this)
        if (state.graduates.isNotEmpty()) {
            binding.tvGraduates.text = "지금까지 ${state.graduates.size}마리를 키웠어요. 도감에서 확인할 수 있어요!"
            binding.tvGraduates.visibility = android.view.View.VISIBLE
        }

        binding.btnStart.setOnClickListener { start() }
    }

    // 펫 선택
    private fun select(type: PetType) {
        selected = type
        cards.forEach { (t, c) ->
            c.root.setBackgroundResource(if (t == type) R.drawable.bg_card_selected else R.drawable.bg_card)
        }
    }

    // 키우기 시작
    private fun start() {
        val type = selected
        if (type == null) {
            Toast.makeText(this, "펫을 골라주세요!", Toast.LENGTH_SHORT).show()
            return
        }
        val name = binding.etName.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            Toast.makeText(this, "이름을 지어주세요!", Toast.LENGTH_SHORT).show()
            return
        }
        val state = GameRepository.get(this)
        state.adopt(type, name)
        GameRepository.save(this)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
