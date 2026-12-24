package com.example.otakumaster.ui.screens.home.layout

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.glass.rememberGlassSource
import com.example.otakumaster.ui.glass.glassAt
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.core.GlassQuality
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

/**
 * OtakuMaster 首页整体布局框架。
 *
 * 负责：
 *
 * 1. 获取首页实际可用空间；
 * 2. 计算首页布局策略；
 * 3. 限制超宽窗口下的内容宽度；
 * 4. 统一首页水平边距；
 * 5. 组织可选头部区域；
 * 6. 支持固定头部；
 * 7. 支持滚动头部；
 * 8. 为后续功能提供可扩展插槽；
 * 9. 为内容区域提供有限高度约束。
 *
 * 不负责：
 *
 * 1. 数据库查询；
 * 2. 番剧状态分类逻辑；
 * 3. 搜索及筛选逻辑；
 * 4. 番剧或系列卡片绘制；
 * 5. 一级导航显示；
 * 6. 系统状态栏及导航栏 Insets；
 * 7. 页面路由跳转。
 *
 * 本组件应当放置在已经扣除系统安全区域
 * 及一级导航区域的页面内容容器中。
 *
 * 不需要再次添加固定底部导航高度。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun HomeScreenLayout(

    /**
     * 外部布局 Modifier。
     */
    modifier: Modifier = Modifier,

    /**
     * 首页布局策略配置。
     */
    config: HomeLayoutConfig = HomeLayoutConfig(),

    /**
     * 首页背景颜色。
     */
    containerColor: Color =
        MaterialTheme.colorScheme.background,
    wallpaper: HomeWallpaper? = null,
    feedOwnsPadding: Boolean = false,

    /**
     * 可选的实际头部测量高度。
     *
     * 默认不提供，使用配置中的预计高度。
     *
     * 只有测量结果与当前布局模式、
     * 当前宽度及字体缩放相匹配时，
     * 才应将其传入。
     *
     * 不应直接把旧布局模式的测量结果
     * 用于新的布局模式。
     */
    measuredHeaderHeight: androidx.compose.ui.unit.Dp? = null,

    /**
     * 是否强制使用滚动头部。
     *
     * 可用于外部已经确认固定头部空间不足，
     * 或测试指定头部策略的场景。
     *
     * 默认由布局计算策略自动决定。
     */
    forceScrollableHeader: Boolean = false,

    /**
     * 可选页面标题区域。
     *
     * 当布局策略建议隐藏非必要标题时，
     * 该区域不会被绘制。
     *
     * 不应将必须保留的搜索、添加、
     * 状态分类等操作仅放在此区域。
     */
    header: (@Composable (HomeLayoutInfo) -> Unit)? = null,

    /**
     * 可选搜索区域。
     *
     * 即使进入紧凑高度模式，
     * 只要提供该插槽就应继续显示。
     */
    search: (@Composable (HomeLayoutInfo) -> Unit)? = null,

    /**
     * 可选状态分类区域。
     */
    statusFilter: (@Composable (HomeLayoutInfo) -> Unit)? = null,

    /**
     * 可选工具区域。
     *
     * 后续可以用于排序、筛选、
     * 展示方式及其他实际功能。
     *
     * 当前未实现时传入 null，
     * 不创建额外占位。
     */
    toolbar: (@Composable (HomeLayoutInfo) -> Unit)? = null,

    /**
     * 实际页面内容。
     *
     * layoutInfo：
     * 当前有效首页布局策略。
     *
     * scrollableHeader：
     * 需要放入内容滚动容器的头部内容。
     *
     * 固定头部模式下为 null。
     *
     * 滚动头部模式下，
     * 调用方必须将该内容放入自身
     * 滚动容器的适当位置。
     *
     * 例如 LazyVerticalGrid 的全宽项目。
     *
     * 不应直接在本组件外部使用
     * 普通 verticalScroll 包裹整个页面。
     */
    content: @Composable (
        layoutInfo: HomeLayoutInfo,
        scrollableHeader: (@Composable () -> Unit)?
    ) -> Unit

) {

    val density = LocalDensity.current

    val fontScale = density.fontScale

    BoxWithConstraints(

        modifier = modifier

            .fillMaxSize()

            .background(containerColor),

        contentAlignment = Alignment.TopCenter

    ) {

        // 首页必须具有有限的布局尺寸。
        //
        // 防止被错误地放置在无限高度的
        // 外部纵向滚动容器中。
        require(
            constraints.hasBoundedWidth &&
                    constraints.hasBoundedHeight
        ) {
            "HomeScreenLayout 必须具有有限宽度及高度"
        }

        // 读取当前首页实际获得的尺寸。
        //
        // 此处不使用整个设备窗口宽度，
        // 因为外部导航栏可能已经占用部分空间。
        val availableWidth = maxWidth

        val availableHeight = maxHeight

        // 先按未被输入法压缩的窗口计算模式与宽度，键盘只改变内部列表的可用高度。
        val controls = glassAt(GlassLocation.Controls).quality
        val cards = glassAt(GlassLocation.Cards).quality
        val headerQuality = glassAt(GlassLocation.Header).quality
        val imageSource = if (wallpaper == null) null else
            rememberGlassSource(listOf(controls, cards, headerQuality).firstOrNull { it != GlassQuality.Off }
                ?: GlassQuality.Off)
        if (wallpaper != null) {
            HomeWallpaperLayer(wallpaper, containerColor, imageSource, Modifier.matchParentSize())
        }

        val calculatedLayoutInfo = remember(

            availableWidth,

            availableHeight,

            fontScale,

            config,

            measuredHeaderHeight

        ) {

            calculateHomeLayout(

                availableWidth = availableWidth,

                availableHeight = availableHeight,

                fontScale = fontScale,

                config = config,

                measuredHeaderHeight = measuredHeaderHeight
            )
        }

        // 外部确认头部需要滚动时，
        // 允许覆盖自动计算的头部策略。
        //
        // 其他布局信息保持原样，
        // 不改变页面尺寸、间距和功能显示条件。
        val layoutInfo = if (

            forceScrollableHeader &&
            calculatedLayoutInfo.hasFixedHeader

        ) {

            calculatedLayoutInfo.copy(
                headerPlacement =
                    HomeHeaderPlacement.Scrollable
            )

        } else {

            calculatedLayoutInfo
        }

        val hasVisibleHeader =
            header != null &&
                    layoutInfo.showPageTitle

        val hasHeaderContent =
            hasVisibleHeader ||
                    search != null ||
                    statusFilter != null ||
                    toolbar != null

        // 超宽窗口下限制首页内容宽度，
        // 并由外层 BoxWithConstraints 负责水平居中。
        //
        // 吸顶列表把边距放在内容内部，为工具栏的阴影保留左右绘制空间。
        Column(

            modifier = Modifier

                .width(layoutInfo.contentWidth)

                .fillMaxSize()
                .imePadding()
                .padding(horizontal = if (feedOwnsPadding) 0.dp else layoutInfo.horizontalPadding)

        ) {

            // 将头部定义为独立的可组合内容。
            //
            // 固定和滚动模式复用同一份头部组织逻辑，
            // 避免两套实现逐渐产生不同业务行为。
            val headerContent:
                    (@Composable () -> Unit)? = if (
                hasHeaderContent
            ) {

                {

                    HomeLayoutHeaderContent(

                        layoutInfo = layoutInfo,

                        header = header,

                        search = search,

                        statusFilter = statusFilter,

                        toolbar = toolbar
                    )
                }

            } else {

                null
            }

            if (

                layoutInfo.hasFixedHeader &&
                headerContent != null

            ) {

                headerContent()
            }

            // 内容区域始终具有有限的剩余高度。
            //
            // 固定头部占用实际测量高度，
            // 不使用配置中的预计高度作为
            // 强制组件高度。
            //
            // 滚动头部模式下，
            // 整个剩余空间交给内容容器。
            Box(

                modifier = Modifier

                    .fillMaxWidth()

                    .weight(1f)

            ) {

                CompositionLocalProvider(LocalHomeWallpaperSource provides imageSource,
                    LocalHasHomeWallpaper provides (wallpaper != null)) {
                    content(layoutInfo, if (layoutInfo.hasScrollableHeader) headerContent else null)
                }
            }
        }
    }
}

/**
 * 首页头部实际内容组织。
 *
 * 只创建调用方已经提供的功能区域。
 *
 * 不为尚未实现的业务功能保留空白。
 *
 * 横向组合模式下，
 * 搜索和分类区域优先共享一行。
 *
 * 具体业务组件仍应具有
 * 适应局部有限宽度的能力。
 */
@Composable
private fun HomeLayoutHeaderContent(

    layoutInfo: HomeLayoutInfo,

    header: (@Composable (HomeLayoutInfo) -> Unit)?,

    search: (@Composable (HomeLayoutInfo) -> Unit)?,

    statusFilter: (@Composable (HomeLayoutInfo) -> Unit)?,

    toolbar: (@Composable (HomeLayoutInfo) -> Unit)?

) {

    Column(

        modifier = Modifier

            .fillMaxWidth()

            .padding(
                bottom = layoutInfo.sectionSpacing
            ),

        verticalArrangement = Arrangement.spacedBy(
            layoutInfo.sectionSpacing
        )

    ) {

        // 页面主标题属于可调整的头部信息。
        //
        // 紧凑高度模式下可以隐藏，
        // 为实际业务内容保留更多空间。
        if (

            layoutInfo.showPageTitle &&
            header != null

        ) {

            header(layoutInfo)
        }

        // 当实际内部宽度足够时，
        // 允许搜索区域及状态分类区域组合排列。
        //
        // 如果其中一个区域不存在，
        // 不创建无意义的横向占位。
        if (

            layoutInfo.usesInlineControls &&
            search != null &&
            statusFilter != null

        ) {

            Row(

                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically,

                horizontalArrangement =
                    Arrangement.spacedBy(
                        layoutInfo.sectionSpacing
                    )

            ) {

                Box(

                    modifier = Modifier.weight(1f)

                ) {

                    search(layoutInfo)
                }

                Box(

                    modifier = Modifier.weight(1f)

                ) {

                    statusFilter(layoutInfo)
                }
            }

        } else {

            // 普通手机或横向空间不足的环境，
            // 保持搜索、分类各自独立占用一行。
            if (search != null) {

                search(layoutInfo)
            }

            if (statusFilter != null) {

                statusFilter(layoutInfo)
            }
        }

        // 后续工具区域可独立加入，
        // 当前没有内容时不保留任何高度。
        if (toolbar != null) {

            toolbar(layoutInfo)
        }
    }
}
