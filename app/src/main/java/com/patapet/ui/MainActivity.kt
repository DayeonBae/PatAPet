package com.patapet.ui

import android.Manifest
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.TooltipCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.patapet.R
import com.patapet.data.GameConfig
import com.patapet.data.GameRepository
import com.patapet.data.GameState
import com.patapet.data.PetType
import com.patapet.data.ShopCatalog
import com.patapet.databinding.ActivityMainBinding
import com.patapet.logic.PetActions
import com.patapet.logic.StatEngine
import com.patapet.logic.StatWarnings
import com.patapet.logic.TimeUtil
import com.patapet.notify.NotificationHelper
import java.text.NumberFormat
import kotlin.math.roundToInt

// 메인 화면 (방)
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var state: GameState

    private val handler = Handler(Looper.getMainLooper())
    private var tickCount = 0
    private var lastPatTime = 0L
    private lateinit var petAnimator: PetAnimator
    private var dialogShowing = false

    // 스탯 % 말풍선
    private var statPopup: PopupWindow? = null
    private var statPopupKey: String? = null
    private val hideStatPopup = Runnable { statPopup?.dismiss() }

    private val hideSpeech = Runnable { binding.tvSpeech.visibility = android.view.View.INVISIBLE }

    // 1초마다 화면 갱신
    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 1000)
        }
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // 펫이 없으면 펫 선택 화면으로
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = GameRepository.get(this)

        if (state.pet == null) {
            startActivity(Intent(this, SelectPetActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        petAnimator = PetAnimator(
            container = binding.petContainer,
            image = binding.ivPet,
            followers = listOf(binding.tvSpeech, binding.tvZzz),
            roamRange = { binding.ivRug.width * 0.3f }
        )
        setupClicks()
        askNotificationPermission()

        if (!state.tutorialSeen) {
            state.tutorialSeen = true
            GameRepository.save(this)
            startActivity(Intent(this, TutorialActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (!::binding.isInitialized) return
        if (state.pet == null) {
            startActivity(Intent(this, SelectPetActivity::class.java))
            finish()
            return
        }
        tick()
        petAnimator.start()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        if (!::binding.isInitialized) return
        handler.removeCallbacks(ticker)
        statPopup?.dismiss()
        petAnimator.stop()
        GameRepository.save(this)
    }

    // 버튼/터치 연결
    private fun setupClicks() = with(binding) {
        petContainer.setOnClickListener { onPatPet() }
        petContainer.setOnLongClickListener { toggleSleep(); true }
        ivLamp.setOnClickListener { toggleSleep() }
        ivFoodBowl.setOnClickListener { showFeedDialog() }

        btnShop.setOnClickListener { startActivity(Intent(this@MainActivity, ShopActivity::class.java)) }
        btnCollection.setOnClickListener { startActivity(Intent(this@MainActivity, CollectionActivity::class.java)) }
        btnPlay.setOnClickListener { openIfAwake(YardActivity::class.java) }
        btnBath.setOnClickListener { openIfAwake(BathActivity::class.java) }
        btnMinigame.setOnClickListener { startActivity(Intent(this@MainActivity, MinigameActivity::class.java)) }
        btnSettings.setOnClickListener { showSettingsDialog() }

        // 스탯 이름이나 바를 누르면 정확한 % 표시
        listOf(
            Triple(lblFullness, pbFullness, "fullness"),
            Triple(lblCleanliness, pbCleanliness, "cleanliness"),
            Triple(lblHappiness, pbHappiness, "happiness"),
            Triple(lblFatigue, pbFatigue, "fatigue")
        ).forEach { (label, bar, key) ->
            label.setOnClickListener { showStatTip(bar, key) }
            bar.setOnClickListener { showStatTip(bar, key) }
        }
    }

    // 펫 쓰다듬기
    private fun onPatPet() {
        val now = System.currentTimeMillis()
        if (now - lastPatTime < GameConfig.PAT_COOLDOWN_MS) return
        lastPatTime = now
        val r = PetActions.pat(state)
        speak(r.message)
        if (r.success) petAnimator.happy()
        refreshUi()
    }

    // 깨어 있을 때만 욕실/마당 열기
    private fun openIfAwake(cls: Class<*>) {
        if (state.pet?.sleeping == true) {
            speak(PetActions.SLEEPING_MSG)
            return
        }
        GameRepository.save(this)
        startActivity(Intent(this, cls))
    }

    // 재우기/깨우기
    private fun toggleSleep() {
        showResult(PetActions.toggleSleep(state))
    }

    // 결과 말풍선 + 저장
    private fun showResult(r: PetActions.Result) {
        speak(r.message)
        refreshUi()
        GameRepository.save(this)
    }

    // 스탯 업데이트, 진화/경고 확인
    private fun tick() {
        val result = StatEngine.update(state)
        refreshUi()

        if (result.woke) speak("잘 잤다! 개운해요")
        result.evolvedToStage?.let { onEvolved(it) }

        checkWarnings()

        tickCount++
        if (tickCount % 10 == 0) GameRepository.save(this)
    }

    // 상태바, 펫, 가구, 밝기 표시
    private fun refreshUi() {
        val pet = state.pet ?: return
        with(binding) {
            val isDay = TimeUtil.isDay()
            tvDay.text = "${TimeUtil.dayNumber(pet.adoptedAt)}일차 ${if (isDay) "낮" else "밤"}"
            ivDayNight.setImageResource(if (isDay) R.drawable.ic_sun else R.drawable.ic_moon)
            tvName.text = "이름 : ${pet.name}"
            tvGrowth.text = if (pet.isAdult) "성장 : MAX" else "성장 : ${pet.growth.toInt()}%"
            tvGold.text = "골드 : ${NumberFormat.getInstance().format(state.gold)}G"

            setBar(pbFullness, pet.fullness, warn = pet.fullness < GameConfig.WARN_LOW)
            setBar(pbHappiness, pet.happiness, warn = pet.happiness < GameConfig.WARN_LOW)
            setBar(pbCleanliness, pet.cleanliness, warn = pet.cleanliness < GameConfig.WARN_LOW)
            setBar(pbFatigue, pet.fatigue, warn = pet.fatigue > GameConfig.WARN_FATIGUE_HIGH)

            // 마우스를 올리면 % 표시 (툴팁) + 열려 있는 말풍선 갱신
            TooltipCompat.setTooltipText(pbFullness, statText("fullness"))
            TooltipCompat.setTooltipText(pbCleanliness, statText("cleanliness"))
            TooltipCompat.setTooltipText(pbHappiness, statText("happiness"))
            TooltipCompat.setTooltipText(pbFatigue, statText("fatigue"))
            statPopupKey?.let { key -> (statPopup?.contentView as? TextView)?.text = statText(key) }

            petAnimator.setPet(
                pet.type.imageFor(pet.stage),
                pet.type.blinkImageFor(this@MainActivity, pet.stage),
                pet.type.sleepImageFor(this@MainActivity, pet.stage)
            )
            petAnimator.setSleeping(pet.sleeping)
            tvZzz.visibility = if (pet.sleeping) android.view.View.VISIBLE else android.view.View.GONE

            val placed = state.placedFurniture
            val hasLamp = ShopCatalog.FURN_LAMP in placed
            ivWindow.visibleIf(ShopCatalog.FURN_WINDOW in placed)
            ivLamp.visibleIf(hasLamp)
            ivLamp.setImageResource(if (pet.sleeping) R.drawable.img_lamp_off else R.drawable.img_lamp_on)

            viewDark.alpha = when {
                pet.sleeping -> 0.55f
                !isDay && hasLamp -> 0.12f
                !isDay -> 0.3f
                else -> 0f
            }

            ivFurnCushion.visibleIf(ShopCatalog.FURN_CUSHION in placed)
            ivFurnToybox.visibleIf(ShopCatalog.FURN_TOYBOX in placed)
            ivFurnFeeder.visibleIf(ShopCatalog.FURN_FEEDER in placed)
            ivFurnPurifier.visibleIf(ShopCatalog.FURN_PURIFIER in placed)
            ivFurnPlaymat.visibleIf(ShopCatalog.FURN_PLAYMAT in placed)
            ivFurnPlant.visibleIf(ShopCatalog.FURN_PLANT in placed)
        }
    }

    // 스탯 이름 + 정확한 %
    private fun statText(key: String): String {
        val pet = state.pet ?: return ""
        val (name, value) = when (key) {
            "fullness" -> getString(R.string.stat_fullness) to pet.fullness
            "cleanliness" -> getString(R.string.stat_cleanliness) to pet.cleanliness
            "happiness" -> getString(R.string.stat_happiness) to pet.happiness
            else -> getString(R.string.stat_fatigue) to pet.fatigue
        }
        return "$name %.1f%%".format(value)
    }

    // 바 아래에 % 말풍선 띄우기 (2초 뒤 사라짐)
    private fun showStatTip(anchor: View, key: String) {
        statPopup?.dismiss()
        val pad = (8 * resources.displayMetrics.density).toInt()
        val tv = TextView(this).apply {
            text = statText(key)
            textSize = 14f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_dark))
            setBackgroundResource(R.drawable.bg_speech)
            setPadding(pad * 2, pad, pad * 2, pad)
        }
        val popup = PopupWindow(tv, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, false)
        popup.isOutsideTouchable = true
        popup.elevation = 6f
        popup.setOnDismissListener { statPopupKey = null }
        popup.showAsDropDown(anchor, 0, pad / 2)
        statPopup = popup
        statPopupKey = key
        handler.removeCallbacks(hideStatPopup)
        handler.postDelayed(hideStatPopup, 2000)
    }

    // 스탯 바 (경고 시 빨간색)
    private fun setBar(bar: ProgressBar, value: Double, warn: Boolean) {
        bar.progress = value.roundToInt()
        val color = ContextCompat.getColor(this, if (warn) R.color.stat_warn else R.color.stat_fill)
        bar.progressTintList = ColorStateList.valueOf(color)
    }

    private fun android.view.View.visibleIf(show: Boolean) {
        visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
    }

    // 스탯 경고 팝업
    private fun checkWarnings() {
        val pet = state.pet ?: return
        state.warnedStats.removeAll(StatWarnings.recovered(pet))
        if (!state.notificationsEnabled || dialogShowing) return

        val w = StatWarnings.current(pet).firstOrNull { it.key !in state.warnedStats } ?: return
        state.warnedStats += w.key
        dialogShowing = true
        AlertDialog.Builder(this)
            .setTitle(w.title)
            .setMessage(w.message)
            .setPositiveButton("확인", null)
            .setOnDismissListener { dialogShowing = false }
            .show()
    }

    // 알림 권한 요청
    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            state.notificationsEnabled && !NotificationHelper.canNotify(this)
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // 진화 팝업
    private fun onEvolved(stage: Int) {
        val pet = state.pet ?: return
        GameRepository.save(this)
        val iv = android.widget.ImageView(this).apply {
            setImageResource(pet.type.imageFor(stage))
            adjustViewBounds = true
            maxHeight = (200 * resources.displayMetrics.density).toInt()
            setPadding(40, 40, 40, 40)
        }
        dialogShowing = true
        AlertDialog.Builder(this)
            .setTitle("진화했어요!")
            .setMessage("${pet.name}이(가) '${PetType.stageName(stage)}' 모습이 되었어요.\n도감에 등록되었어요!")
            .setView(iv)
            .setPositiveButton("좋아요") { _, _ ->
                if (pet.isAdult) showAdultDialog()
            }
            .setOnDismissListener { dialogShowing = false }
            .show()
        petAnimator.spin()
    }

    // 다 자랐을 때 팝업
    private fun showAdultDialog() {
        val pet = state.pet ?: return
        state.adultNoticeShown = true
        AlertDialog.Builder(this)
            .setTitle("다 자랐어요!")
            .setMessage("${pet.name}이(가) 모두 자랐어요.\n이제 새로운 펫을 키울 수 있어요. (설정에서도 가능)")
            .setPositiveButton("새 펫 키우기") { _, _ -> graduate() }
            .setNegativeButton("조금 더 함께하기", null)
            .show()
    }

    // 새 펫 키우기
    private fun graduate() {
        state.graduate()
        GameRepository.save(this)
        startActivity(Intent(this, SelectPetActivity::class.java))
        finish()
    }

    // 먹이 고르기
    private fun showFeedDialog() {
        val pet = state.pet ?: return
        if (pet.sleeping) { speak(PetActions.SLEEPING_MSG); return }

        val usable = (ShopCatalog.foods + listOfNotNull(ShopCatalog.find(ShopCatalog.VITAMIN)))
            .filter { state.itemCount(it.id) > 0 }
        if (usable.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("먹이가 없어요")
                .setMessage("상점에서 먹이를 사 올까요?")
                .setPositiveButton("상점 가기") { _, _ -> startActivity(Intent(this, ShopActivity::class.java)) }
                .setNegativeButton("취소", null)
                .show()
            return
        }
        val labels = usable.map { "${it.name} (${state.itemCount(it.id)}개) - ${it.description}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("무엇을 줄까요?")
            .setItems(labels) { _, which ->
                val item = usable[which]
                val r = if (item.id == ShopCatalog.VITAMIN) PetActions.useVitamin(state)
                else PetActions.feed(state, item.id)
                showResult(r)
                if (r.success) {
                    petAnimator.eat()
                    ObjectAnimator.ofFloat(binding.ivFoodBowl, "rotation", 0f, -6f, 6f, -4f, 0f)
                        .setDuration(400).start()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 설정 메뉴
    private fun showSettingsDialog() {
        val pet = state.pet ?: return
        val options = mutableListOf<Pair<String, () -> Unit>>()
        fun option(label: String, action: () -> Unit) { options.add(label to action) }

        option("📖 튜토리얼") { startActivity(Intent(this, TutorialActivity::class.java)) }

        option(if (state.notificationsEnabled) "🔔 알림 끄기" else "🔕 알림 켜기") {
            state.notificationsEnabled = !state.notificationsEnabled
            if (state.notificationsEnabled) askNotificationPermission()
            GameRepository.save(this)
            speak(if (state.notificationsEnabled) "알림을 켰어요" else "알림을 껐어요")
        }
        if (pet.isAdult) {
            option("🐾 새로운 펫 키우기") { showAdultDialog() }
        }
        option("🔄 게임 초기화") {
            AlertDialog.Builder(this)
                .setTitle("게임 초기화")
                .setMessage("모든 데이터(골드, 도감, 아이템)가 삭제돼요. 정말 초기화할까요?")
                .setPositiveButton("초기화") { _, _ ->
                    GameRepository.reset(this)
                    startActivity(Intent(this, SelectPetActivity::class.java))
                    finish()
                }
                .setNegativeButton("취소", null)
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("설정")
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .setNegativeButton("닫기", null)
            .show()
    }

    // 말풍선
    private fun speak(text: String) {
        if (text.isBlank()) return
        binding.tvSpeech.text = text
        binding.tvSpeech.visibility = android.view.View.VISIBLE
        handler.removeCallbacks(hideSpeech)
        handler.postDelayed(hideSpeech, 2000)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
