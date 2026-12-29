package com.promyth74.armax.core

/**
 * Android 15 (API 35) safe collection helpers.
 * Never call MutableList.removeFirst() or removeLast() when compiling with compileSdk = 35
 * (JDK 21 SequencedCollection causes NoSuchMethodError on Android 14 and below).
 */
fun <T> MutableList<T>.safeRemoveFirst(): T? = if (isEmpty()) null else removeAt(0)

fun <T> MutableList<T>.safeRemoveLast(): T? = if (isEmpty()) null else removeAt(lastIndex)
