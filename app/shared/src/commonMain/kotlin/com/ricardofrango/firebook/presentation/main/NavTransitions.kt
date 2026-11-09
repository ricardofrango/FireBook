package com.ricardofrango.firebook.presentation.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.navigation.NavBackStackEntry

/** Duration of a screen change, in milliseconds. */
const val SCREEN_TRANSITION_MILLIS = 300

/**
 * Screen changes of the app's navigation: a new screen slides in from the right and the current one moves out
 * to the left; going back reverses it. [instant] tells which changes must not slide, for example switching
 * sections in the navigation bar.
 */
class NavTransitions(private val instant: (from: NavBackStackEntry, to: NavBackStackEntry) -> Boolean = { _, _ -> false }) {

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (instant(initialState, targetState)) EnterTransition.None else slideIntoContainer(SlideDirection.Left, tween(SCREEN_TRANSITION_MILLIS))
    }

    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (instant(initialState, targetState)) ExitTransition.None else slideOutOfContainer(SlideDirection.Left, tween(SCREEN_TRANSITION_MILLIS))
    }

    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (instant(initialState, targetState)) EnterTransition.None else slideIntoContainer(SlideDirection.Right, tween(SCREEN_TRANSITION_MILLIS))
    }

    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (instant(initialState, targetState)) ExitTransition.None else slideOutOfContainer(SlideDirection.Right, tween(SCREEN_TRANSITION_MILLIS))
    }
}
