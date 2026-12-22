package com.patapet.ui

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import com.patapet.R
import com.patapet.data.GameRepository
import com.patapet.databinding.ActivityTutorialBinding

// 튜토리얼
class TutorialActivity : AppCompatActivity() {
    private data class Page(@DrawableRes val image: Int, val title: String, val body: String)

    // 페이지 내용
    private val pages = listOf(
        Page(R.drawable.ic_app, "PAT A PET에 온 걸 환영해요!",
            "펫을 쓰다듬고, 먹이고, 씻기고, 놀아주면서 키우는 힐링 게임이에요.\n잘 돌봐주면 펫이 두 번 진화해서 어른이 돼요."),
        Page(R.drawable.ic_sun, "상단 상태바 보기",
            "• 왼쪽 위: 키운 날짜와 낮/밤\n• 포만감·행복도·청결도: 높을수록 좋아요\n• 피로도: 낮을수록 좋아요\n• 오른쪽: 이름, 성장 %, 설정(톱니바퀴)\n\n바가 빨갛게 변하면 돌봄이 필요하다는 뜻이에요."),
        Page(R.drawable.pet_cat_1, "쓰다듬기와 재우기",
            "• 펫을 톡 누르면 쓰다듬기 (행복도 +)\n• 펫을 길게 누르면 재우기 / 깨우기\n• 램프를 사면 램프를 눌러서 재울 수도 있어요\n\n자는 동안 피로도가 회복돼요. 피로도가 다 회복되면 스스로 일어나요."),
        Page(R.drawable.img_food_bowl, "먹이 주기",
            "방에 있는 밥그릇을 누르면 먹이를 줄 수 있어요.\n먹이(사료, 간식)와 영양제는 상점에서 사요."),
        Page(R.drawable.bath_tub, "목욕하기 (욕실)",
            "하단 '목욕하기'를 누르면 욕실로 가요.\n\n1. 손가락으로 펫을 문질러 거품을 100%까지 내요\n2. '물로 헹구기'를 누르면 목욕 끝! (목욕비 20G)\n\n향기 샴푸가 있으면 자동으로 써서 더 깨끗해져요."),
        Page(R.drawable.toy_ball, "놀아주기 (마당)",
            "하단 '놀아주기'를 누르면 마당으로 가요.\n\n• '공 던지기': 펫이 공을 쫓아가요 (행복도 +, 피로도 +)\n• 잔디를 누르면 펫이 그쪽으로 뛰어가요\n\n마당은 실제 시간에 따라 낮/밤이 바뀌어요. 밤에는 어두워서 놀이 효과가 절반이에요. 정원 가로등을 사면 밤에도 그대로예요."),
        Page(R.drawable.furn_toybox, "상점과 가구",
            "상점에는 소모품과 가구가 있어요.\n가구는 방 / 욕실 / 마당 탭으로 나뉘어 있고, 사면 바로 배치돼요.\n가구마다 스탯이 천천히 떨어지게 해주는 효과가 있어요.\n'배치 해제'로 뺄 수도 있어요."),
        Page(R.drawable.card_back, "미니게임으로 골드 벌기",
            "하단 '미니게임'에서 게임을 골라요.\n\n• 가위바위보: 골드를 걸고 펫과 대결! 이기면 3배, 비기면 그대로, 지면 잃어요\n• 메모리 게임: 같은 그림 짝 맞추기\n• 간식 받기: 펫을 좌우로 움직여 간식 받기 (포만감도 올라요)\n• 따라 하기: 펫의 동작 순서를 기억해서 따라 하기 (행복도도 올라요)"),
        Page(R.drawable.pet_fox_3, "성장과 도감",
            "스탯을 잘 관리하면 성장 %가 올라가요.\n아기 → 어린이 → 어른으로 진화하고, 새 모습은 도감에 등록돼요.\n어른이 되면 새로운 펫을 키울 수 있어요. (설정에서도 가능)"),
        Page(R.drawable.ic_settings, "알림과 설정",
            "스탯이 너무 낮아지면 팝업이나 알림으로 알려줘요.\n설정(톱니바퀴)에서 알림 켜기/끄기, 튜토리얼 다시 보기, 게임 초기화를 할 수 있어요.\n\n그럼 이제 펫과 즐거운 시간 보내세요!")
    )

    private lateinit var binding: ActivityTutorialBinding
    private var index = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTutorialBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val size = (8 * resources.displayMetrics.density).toInt()
        repeat(pages.size) {
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(size / 2, 0, size / 2, 0) }
                setBackgroundResource(R.drawable.bg_card_selected)
            }
            binding.dots.addView(dot)
        }

        binding.btnPrev.setOnClickListener { if (index > 0) { index--; show() } }
        binding.btnNext.setOnClickListener {
            if (index < pages.lastIndex) { index++; show() } else close()
        }
        binding.btnSkip.setOnClickListener { close() }
        show()
    }

    // 페이지 표시
    private fun show() {
        val p = pages[index]
        binding.ivImage.setImageResource(p.image)
        binding.tvHeading.text = p.title
        binding.tvBody.text = p.body
        binding.tvStep.text = "${index + 1} / ${pages.size}"
        binding.btnPrev.isEnabled = index > 0
        binding.btnNext.text = if (index == pages.lastIndex) "시작하기" else "다음"
        for (i in 0 until binding.dots.childCount) {
            binding.dots.getChildAt(i).alpha = if (i == index) 1f else 0.3f
        }
    }

    // 튜토리얼 닫기
    private fun close() {
        GameRepository.get(this).tutorialSeen = true
        GameRepository.save(this)
        finish()
    }
}
