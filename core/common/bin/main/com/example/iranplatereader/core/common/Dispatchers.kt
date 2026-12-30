package com.example.iranplatereader.core.common

fun interface Dispatcher {
    fun dispatch(task: () -> Unit)
}

interface DispatcherProvider {
    val io: Dispatcher
    val computation: Dispatcher
    val main: Dispatcher
}
