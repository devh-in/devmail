/* SPDX-License-Identifier: AGPL-3.0-or-later
 * Ported from Riteshp2001/mpvRx. See third_party/mpvrx/NOTICE.md.
 */
package com.shrivatsav.monomail.feature.inbox.components
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.*

internal object NavigationBarState {
  val backdrop = dev.chrisbanes.haze.HazeState()
  // Scroll-adaptive nav labels: 1f shows icon + label, 0f collapses to icons only so the pill
  // stays legible on narrow screens and gets out of the way while reading a long list.
  var navLabelVisibility: Float by mutableFloatStateOf(1f)
    private set

  private var accumulatedScroll = 0f

  /** Uptime of the latest content scroll delta; plain field so scrolling never recomposes. */
  @Volatile var lastContentScrollUptimeMs = 0L
    private set

  /** Attach once around the tab content; vertical deltas bubble up from the inner lists. */
  val navScrollConnection: NestedScrollConnection =
    object : NestedScrollConnection {
      override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        val delta = available.y
        // Reversing direction restarts the run so a small bounce does not toggle the labels.
        if ((delta < 0f && accumulatedScroll > 0f) || (delta > 0f && accumulatedScroll < 0f)) {
          accumulatedScroll = 0f
        }
        accumulatedScroll += delta
        if (accumulatedScroll < -SCROLL_THRESHOLD_PX) {
          navLabelVisibility = 0f
          accumulatedScroll = 0f
        } else if (accumulatedScroll > SCROLL_THRESHOLD_PX) {
          navLabelVisibility = 1f
          accumulatedScroll = 0f
        }
        return Offset.Zero
      }
    }

  fun expandNavLabels() {
    navLabelVisibility = 1f
    accumulatedScroll = 0f
  }

  private const val SCROLL_THRESHOLD_PX = 60f
}
