package com.focusharbor.service.accessibility

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Safely flattens an active Android [AccessibilityNodeInfo] hierarchy into an immutable
 * [AccessibilityWindowSnapshot] with bounded depth and node count so complex WebViews or
 * scrolling lists cannot stall the accessibility thread (`07_BugFixes.md` §16a).
 */
object AccessibilityNodeExtractor {

    private const val MAX_DEPTH = 24
    private const val MAX_NODES = 500

    fun extract(
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?,
        targetPackage: String,
    ): AccessibilityWindowSnapshot {
        val nodes = ArrayList<AccessibilityNodeSnapshot>(64)
        // A synthetic event (built for re-checks) is not sealed, so reading its source throws. Treat that as "no source".
        val source = runCatching { event.source }.getOrNull()
        if (source != null) {
            appendNode(source, nodes)
        }
        if (root != null) {
            val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
            queue.addLast(root to 0)
            while (queue.isNotEmpty() && nodes.size < MAX_NODES) {
                val (node, depth) = queue.removeFirst()
                // A hidden node's subtree is not visible either: skip it so it does not use up the node budget.
                val visible = runCatching { node.isVisibleToUser }.getOrDefault(true)
                if (!visible) continue
                appendNode(node, nodes)
                if (depth < MAX_DEPTH) {
                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        if (nodes.size + queue.size >= MAX_NODES) break
                        val child = node.getChild(i) ?: continue
                        queue.addLast(child to (depth + 1))
                    }
                }
            }
        }
        return AccessibilityWindowSnapshot(
            packageName = targetPackage,
            className = runCatching { event.className?.toString() }.getOrNull(),
            eventType = runCatching { event.eventType }.getOrDefault(0),
            nodes = nodes,
        )
    }

    private fun appendNode(
        node: AccessibilityNodeInfo,
        out: MutableList<AccessibilityNodeSnapshot>,
    ) {
        if (out.size >= MAX_NODES) return
        val visible = runCatching { node.isVisibleToUser }.getOrDefault(true)
        if (!visible) return
        out.add(
            AccessibilityNodeSnapshot(
                viewIdResourceName = node.viewIdResourceName,
                className = node.className?.toString(),
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                isSelected = node.isSelected,
                isVisibleToUser = visible,
            ),
        )
    }
}
