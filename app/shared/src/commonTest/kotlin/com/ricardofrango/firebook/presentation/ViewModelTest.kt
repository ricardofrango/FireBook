package com.ricardofrango.firebook.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** Runs `viewModelScope` on a test dispatcher. Call [setUp] before and [tearDown] after each test. */
@OptIn(ExperimentalCoroutinesApi::class)
open class ViewModelTest {
    protected val dispatcher: TestDispatcher = StandardTestDispatcher()

    fun setUp() = Dispatchers.setMain(dispatcher)

    fun tearDown() = Dispatchers.resetMain()
}
