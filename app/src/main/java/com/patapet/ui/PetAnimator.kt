package com.patapet.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.annotation.DrawableRes
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

// 펫 움직임 (숨쉬기, 깜빡임, 산책, 점프 등)
class PetAnimator(
    private val container: View,
    private val image: ImageView,
    private val followers: List<View>,
    private val roamRange: () -> Float
) {
    private val handler = Handler(Looper.getMainLooper())
    private val density = container.resources.displayMetrics.density

    private var breath: ValueAnimator? = null
    @DrawableRes private var normalRes = 0
    @DrawableRes private var blinkRes = 0
    @DrawableRes private var sleepRes = 0
    private var facing = 1f
    private var running = false
    var sleeping = false
        private set

    // 혼자 돌아다니기 여부
    var autoMove = true

    // 위아래로 움직일 수 있는 범위 (마당용, 없으면 좌우만)
    var roamYRange: (() -> ClosedFloatingPointRange<Float>)? = null

    // 위치(Y)에 따른 크기 (멀리 갈수록 작게, 마당용)
    var depthScale: ((Float) -> Float)? = null

    // 현재 바닥 위치 (점프 기준점)
    private var baseY = 0f
    private var walkAnim: ValueAnimator? = null

    // 펫 이미지 설정
    fun setPet(@DrawableRes normal: Int, @DrawableRes blink: Int, @DrawableRes sleep: Int = 0) {
        if (normal == normalRes && blink == blinkRes && sleep == sleepRes) return
        normalRes = normal
        blinkRes = blink
        sleepRes = sleep
        showFrame()
    }

    // 잠자기 상태
    fun setSleeping(value: Boolean) {
        if (sleeping == value) return
        sleeping = value
        showFrame()
        if (running) startBreathing()
        if (value) walkTo(0f)
    }

    // 움직임 시작
    fun start() {
        if (running) return
        running = true
        container.post {
            image.pivotX = image.width / 2f
            image.pivotY = image.height.toFloat()
            container.pivotX = container.width / 2f
            container.pivotY = container.height.toFloat()
        }
        startBreathing()
        scheduleIdle()
        scheduleBlink()
    }

    // 움직임 멈춤
    fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
        breath?.cancel()
        walkAnim?.cancel()
    }

    // 기쁠 때 점프
    fun happy() {
        if (sleeping) return
        walkAnim?.cancel()
        val h = -22 * density
        ObjectAnimator.ofFloat(container, "translationY", baseY, baseY + h, baseY, baseY + h * 0.6f, baseY).apply {
            duration = 650
            start()
        }
    }

    // 먹을 때 꾸벅
    fun eat() {
        if (sleeping) return
        ObjectAnimator.ofFloat(container, "rotation", 0f, 7f, 0f, 7f, 0f, 7f, 0f).apply {
            duration = 900
            start()
        }
    }

    // 목욕 후 부르르
    fun shake() {
        if (sleeping) return
        ObjectAnimator.ofFloat(container, "rotation", 0f, -9f, 9f, -9f, 9f, -5f, 5f, 0f).apply {
            duration = 600
            start()
        }
    }

    // 앉아: 몸을 꾹 눌렀다 펴기
    fun sit() {
        ObjectAnimator.ofPropertyValuesHolder(
            container,
            PropertyValuesHolder.ofFloat("scaleY", 1f, 0.78f, 0.78f, 1f),
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.1f, 1.1f, 1f)
        ).apply {
            duration = 650
            start()
        }
    }

    // 손: 한쪽으로 기울였다 돌아오기
    fun paw() {
        ObjectAnimator.ofFloat(container, "rotation", 0f, -16f, -16f, 0f).apply {
            duration = 650
            start()
        }
    }

    // 진화할 때 회전
    fun spin() {
        ObjectAnimator.ofFloat(container, "rotationY", 0f, 360f).apply {
            duration = 800
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    // 현재 이미지 표시
    private fun showFrame() {
        if (normalRes == 0) return
        image.setImageResource(
            when {
                sleeping && sleepRes != 0 -> sleepRes
                sleeping && blinkRes != 0 -> blinkRes
                else -> normalRes
            }
        )
    }

    // 숨쉬기
    private fun startBreathing() {
        breath?.cancel()
        val amp = if (sleeping) 0.05f else 0.025f
        breath = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (sleeping) 1800 else 900
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                image.scaleY = 1f - amp * v
                image.scaleX = facing * (1f + amp * 0.5f * v)
            }
            start()
        }
    }

    // 가끔 산책/깡총/두리번
    private fun scheduleIdle() {
        handler.postDelayed({
            if (!running) return@postDelayed
            if (!sleeping && autoMove) {
                when (Random.nextInt(10)) {
                    in 0..4 -> {
                        val x = (Random.nextFloat() * 2 - 1) * roamRange()
                        val y = roamYRange?.invoke()?.let { r -> r.start + Random.nextFloat() * (r.endInclusive - r.start) }
                        walkTo(x, y)
                    }
                    in 5..7 -> hop()
                    else -> facing = -facing
                }
            }
            scheduleIdle()
        }, Random.nextLong(3000, 6000))
    }

    // 눈 깜빡임
    private fun scheduleBlink() {
        handler.postDelayed({
            if (!running) return@postDelayed
            if (!sleeping && blinkRes != 0) {
                image.setImageResource(blinkRes)
                handler.postDelayed({ if (!sleeping) showFrame() }, 140)
            }
            scheduleBlink()
        }, Random.nextLong(2500, 5000))
    }

    // 깡총
    private fun hop() {
        val h = -14 * density
        ObjectAnimator.ofFloat(container, "translationY", baseY, baseY + h, baseY).apply {
            duration = 320
            start()
        }
    }

    // 걸어가기 (targetY 를 주면 위아래/대각선, fast = 뛰기, onEnd = 도착 후 실행)
    fun walkTo(targetX: Float, targetY: Float? = null, fast: Boolean = false, onEnd: (() -> Unit)? = null) {
        val fromX = container.translationX
        val fromY = baseY
        val toY = targetY ?: baseY
        val distance = hypot(targetX - fromX, toY - fromY)
        if (distance < 4 * density) { onEnd?.invoke(); return }
        // 꼬리가 오른쪽에 있으므로 오른쪽으로 갈 때 좌우 반전 (꼬리가 뒤로)
        if (!sleeping && abs(targetX - fromX) > 2 * density) facing = if (targetX > fromX) -1f else 1f
        val steps = (distance / (18 * density)).toInt().coerceAtLeast(2)
        val stepHeight = if (sleeping) 0f else 6 * density

        walkAnim?.cancel()
        var cancelled = false
        walkAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = (distance / density * (if (fast) 6 else 14)).toLong().coerceIn(300, 2500)
            interpolator = LinearInterpolator()
            addUpdateListener {
                val f = it.animatedFraction
                container.translationX = fromX + (targetX - fromX) * f
                baseY = fromY + (toY - fromY) * f
                container.translationY = baseY - abs(sin(f * steps * Math.PI)).toFloat() * stepHeight
                applyDepth()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    container.translationY = baseY
                    if (!cancelled) onEnd?.invoke()
                }
            })
            start()
        }
    }

    // 멀고 가까움에 따라 크기 조절 + 말풍선 따라가기
    private fun applyDepth() {
        val scale = depthScale?.invoke(baseY) ?: 1f
        container.scaleX = scale
        container.scaleY = scale
        val shrink = container.height * (1f - scale)
        followers.forEach {
            it.translationX = container.translationX
            it.translationY = baseY + shrink
        }
    }
}
