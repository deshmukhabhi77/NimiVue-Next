package com.dhiyugata.nimivue.next.compat

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.launch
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

/** Each legacy subscription owns one cancellable coroutine. */
@Suppress("DEPRECATION")
internal fun <T> suspendSingle(block: suspend () -> T): Observable<T> = Observable.create { subscriber ->
    val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch(
        start = kotlinx.coroutines.CoroutineStart.LAZY,
    ) {
        try {
            val value = block()
            if (!subscriber.isUnsubscribed) subscriber.onNext(value)
            if (!subscriber.isUnsubscribed) subscriber.onCompleted()
        } catch (_: kotlinx.coroutines.CancellationException) {
            // Unsubscribing cancels the request without notifying a departed subscriber.
        } catch (e: Exception) {
            if (!subscriber.isUnsubscribed) subscriber.onError(e)
        }
    }
    subscriber.add(rx.subscriptions.Subscriptions.create { job.cancel() })
    if (!subscriber.isUnsubscribed) job.start()
}
