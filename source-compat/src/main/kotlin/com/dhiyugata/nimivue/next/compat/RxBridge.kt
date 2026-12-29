package com.dhiyugata.nimivue.next.compat

import kotlinx.coroutines.suspendCancellableCoroutine
import rx.Observable
import rx.Subscriber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Exactly one observable result or a failure; cancel unsubscribes. */
internal suspend fun <T> Observable<T>.awaitOne(): T = suspendCancellableCoroutine { continuation ->
    val subscriber = object : Subscriber<T>() {
        override fun onNext(value: T) { continuation.resume(value) }
        override fun onError(error: Throwable) { continuation.resumeWithException(error) }
        override fun onCompleted() = Unit
    }
    continuation.invokeOnCancellation { subscriber.unsubscribe() }
    if (!subscriber.isUnsubscribed) single().subscribe(subscriber)
}
