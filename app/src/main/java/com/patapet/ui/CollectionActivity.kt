package com.patapet.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.patapet.data.GameConfig
import com.patapet.data.GameRepository
import com.patapet.data.PetType
import com.patapet.databinding.ActivityCollectionBinding
import com.patapet.databinding.ItemCollectionRowBinding
import com.patapet.databinding.ItemCollectionStageBinding
import java.text.NumberFormat

// 도감 (못 본 모습은 실루엣)
class CollectionActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCollectionBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCollectionBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }

        val state = GameRepository.get(this)
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"

        val total = PetType.values().size * GameConfig.MAX_STAGE
        binding.tvProgress.text = "수집 ${state.collection.size} / $total"

        val silhouette = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0.6f, 0f
        )))

        PetType.values().forEach { type ->
            val row = ItemCollectionRowBinding.inflate(layoutInflater, binding.container, false)
            row.tvPetName.text = type.displayName

            for (stage in 1..GameConfig.MAX_STAGE) {
                val cell = ItemCollectionStageBinding.inflate(layoutInflater, row.stageRow, false)
                val unlocked = PetType.collectionKey(type, stage) in state.collection
                cell.ivStage.setImageResource(type.imageFor(stage))
                if (unlocked) {
                    cell.ivStage.clearColorFilter()
                    cell.tvStage.text = PetType.stageName(stage)
                } else {
                    cell.ivStage.colorFilter = silhouette
                    cell.tvStage.text = "???"
                }
                row.stageRow.addView(cell.root)
            }

            val raised = state.graduates.filter { it.type == type }
            if (raised.isEmpty()) {
                row.tvRaised.visibility = View.GONE
            } else {
                row.tvRaised.text = "함께한 친구: " + raised.joinToString(", ") { it.name }
            }
            binding.container.addView(row.root)
        }
    }
}
