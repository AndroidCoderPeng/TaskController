package com.pengxh.controller.app.utils

import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * RecyclerView 网格间距装饰
 * @param spanCount 列数
 * @param spacing 间距
 * @param includeEdge 表示网格外侧边缘是否也留间距
 */
class GridSpacingItemDecoration(
    private val spanCount: Int,
    private val spacing: Int,
    private val includeEdge: Boolean
) : RecyclerView.ItemDecoration(){

    init {
        require(spanCount > 0) { "spanCount 必须大于 0" }
        require(spacing >= 0) { "spacing 不能小于 0" }
    }

    override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State
    ) {
        val position = parent.getChildAdapterPosition(view)
        if (position == RecyclerView.NO_POSITION) return

        val gridLayoutManager = parent.layoutManager as? GridLayoutManager
        require(gridLayoutManager == null || gridLayoutManager.spanCount == spanCount) {
            "GridSpacingItemDecoration 的 spanCount 必须与 GridLayoutManager.spanCount 一致"
        }

        val column = position % spanCount

        if (includeEdge) {
            outRect.left = spacing - column * spacing / spanCount
            outRect.right = (column + 1) * spacing / spanCount
            outRect.top = if (position < spanCount) spacing else 0
            outRect.bottom = spacing
        } else {
            outRect.left = column * spacing / spanCount
            outRect.right = spacing - (column + 1) * spacing / spanCount
            outRect.top = if (position >= spanCount) spacing else 0
            outRect.bottom = 0
        }
    }
}