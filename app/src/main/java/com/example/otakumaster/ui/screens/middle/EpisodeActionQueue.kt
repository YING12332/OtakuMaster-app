package com.example.otakumaster.ui.screens.middle

import com.example.otakumaster.data.repository.EpisodeAdjustmentResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * 计划页面的串行操作队列。
 *
 * 由 Application 提供应用级协程作用域，
 * 避免页面切换、列表重组或屏幕旋转取消已接受的操作。
 *
 * 所有集数增减和完成操作按照进入队列的顺序执行。
 */
internal class EpisodeActionQueue(
    scope: CoroutineScope,
    adjust: suspend (String, Int) -> EpisodeAdjustmentResult,
    complete: suspend (String) -> Boolean,
    private val onMessage: (String) -> Unit
) {

    // 使用独立名称保存数据库操作回调，避免与公开方法发生命名冲突。
    private val applyAdjustment = adjust
    private val applyCompletion = complete

    private sealed interface Action {

        data class Adjust(
            val id: String,
            val delta: Int
        ) : Action

        data class Complete(
            val id: String
        ) : Action
    }

    // 不丢弃快速连续点击产生的操作。
    private val actions = Channel<Action>(Channel.UNLIMITED)

    init {
        scope.launch {

            // 单消费者按照顺序执行所有操作。
            for (action in actions) {
                try {
                    when (action) {

                        is Action.Adjust -> {
                            when (
                                applyAdjustment(
                                    action.id,
                                    action.delta
                                )
                            ) {
                                EpisodeAdjustmentResult.Updated ->
                                    Unit

                                EpisodeAdjustmentResult.NotFound ->
                                    onMessage("番剧已删除或不存在")

                                EpisodeAdjustmentResult.NotRecorded ->
                                    onMessage("当前集数未记录")

                                EpisodeAdjustmentResult.BelowZero ->
                                    onMessage("无法小于0")

                                EpisodeAdjustmentResult.Overflow ->
                                    onMessage("集数已达到上限")
                            }
                        }

                        is Action.Complete -> {
                            val success = applyCompletion(action.id)

                            onMessage(
                                if (success) {
                                    "移动成功"
                                } else {
                                    "番剧已删除或不存在"
                                }
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {

                    // 单次操作失败不影响队列中的后续操作。
                    onMessage(
                        if (action is Action.Adjust) {
                            "修改失败"
                        } else {
                            "移动失败"
                        }
                    )
                }
            }
        }
    }

    /**
     * 提交相对集数调整，不直接执行数据库操作。
     */
    fun adjust(id: String, delta: Int) {
        if (actions.trySend(Action.Adjust(id, delta)).isFailure) {
            onMessage("修改失败，请重试")
        }
    }

    /**
     * 提交移动到看完的操作。
     */
    fun complete(id: String) {
        if (actions.trySend(Action.Complete(id)).isFailure) {
            onMessage("移动失败，请重试")
        }
    }
}