package com.patapet.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.patapet.R
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.data.ItemKind
import com.patapet.data.Place
import com.patapet.data.ShopCatalog
import com.patapet.data.ShopItem
import com.patapet.databinding.ActivityShopBinding
import com.patapet.databinding.ItemShopBinding
import java.text.NumberFormat

// 상점 (소모품 / 방 / 욕실 / 마당)
class ShopActivity : AppCompatActivity() {
    private lateinit var binding: ActivityShopBinding
    private lateinit var state: GameState
    private val adapter = ShopAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityShopBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = GameRepository.get(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.rvItems.layoutManager = LinearLayoutManager(this)
        binding.rvItems.adapter = adapter

        binding.tabs.addTab(binding.tabs.newTab().setText(R.string.shop_tab_consumable))
        Place.values().forEach { binding.tabs.addTab(binding.tabs.newTab().setText("${it.label} 가구")) }
        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = showTab(tab.position)
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
        showTab(0)
        updateGold()
    }

    override fun onPause() {
        super.onPause()
        GameRepository.save(this)
    }

    // 탭별 상품 보여주기
    private fun showTab(position: Int) {
        adapter.items = if (position == 0) {
            ShopCatalog.items.filter { it.kind == ItemKind.CONSUMABLE }
        } else {
            val place = Place.values()[position - 1]
            ShopCatalog.items.filter { it.kind == ItemKind.FURNITURE && it.place == place }
        }
        adapter.notifyDataSetChanged()
    }

    private fun updateGold() {
        binding.tvGold.text = "${NumberFormat.getInstance().format(state.gold)}G"
    }

    // 구매 (가구는 바로 배치)
    private fun buy(item: ShopItem) {
        if (item.kind == ItemKind.FURNITURE && item.id in state.ownedFurniture) return
        if (state.gold < item.price) {
            Toast.makeText(this, "골드가 부족해요! 미니게임으로 벌어봐요", Toast.LENGTH_SHORT).show()
            return
        }
        state.gold -= item.price
        if (item.kind == ItemKind.CONSUMABLE) {
            state.addItem(item.id)
        } else {
            state.ownedFurniture += item.id
            state.placedFurniture += item.id
        }
        Toast.makeText(this, "${item.name} 구매 완료!", Toast.LENGTH_SHORT).show()
        GameRepository.save(this)
        updateGold()
        adapter.notifyDataSetChanged()
    }

    // 가구 배치/해제
    private fun togglePlace(item: ShopItem) {
        if (item.id in state.placedFurniture) state.placedFurniture -= item.id
        else state.placedFurniture += item.id
        GameRepository.save(this)
        adapter.notifyDataSetChanged()
    }

    // 상품 목록
    inner class ShopAdapter : RecyclerView.Adapter<ShopAdapter.VH>() {
        var items: List<ShopItem> = emptyList()

        inner class VH(val b: ItemShopBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemShopBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val b = holder.b
            b.ivIcon.setImageResource(item.icon)
            b.tvName.text = item.name
            b.tvDesc.text = item.description

            if (item.kind == ItemKind.CONSUMABLE) {
                b.tvPrice.text = "${item.price}G · 보유 ${state.itemCount(item.id)}개"
                b.btnBuy.isEnabled = true
                b.btnBuy.text = "구매"
                b.btnPlace.visibility = View.GONE
            } else {
                val owned = item.id in state.ownedFurniture
                val placed = item.id in state.placedFurniture
                b.tvPrice.text = if (owned) "보유 중" else "${item.price}G"
                b.btnBuy.isEnabled = !owned
                b.btnBuy.text = if (owned) "구매함" else "구매"
                b.btnPlace.visibility = if (owned) View.VISIBLE else View.GONE
                b.btnPlace.text = if (placed) "배치 해제" else "배치하기"
                b.btnPlace.setOnClickListener { togglePlace(item) }
            }
            b.btnBuy.setOnClickListener { buy(item) }
        }
    }
}
