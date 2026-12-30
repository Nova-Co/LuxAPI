package com.novaco.luxapi.commons.event

import org.slf4j.LoggerFactory
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Consumer

/**
 * The central dispatcher for the cross-platform event system.
 * Handles the registration of listeners and the broadcasting of events.
 */
object EventBus {

    private class Handler(val owner: Any, val method: Method?, val name: String, val call: (LuxEvent) -> Unit)

    private val logger = LoggerFactory.getLogger(EventBus::class.java)
    private val listeners = ConcurrentHashMap<Class<out LuxEvent>, MutableList<Handler>>()

    /**
     * Registers an object containing methods annotated with @Subscribe. Each method needs exactly
     * one parameter, a [LuxEvent] type; any other annotated method is logged and ignored.
     * Registering the same object again changes nothing.
     *
     * A method receives only events of exactly its parameter's class, not of subclasses, and only
     * methods declared in the listener's own class count, not inherited ones.
     */
    fun register(listener: Any) {
        listener.javaClass.declaredMethods.forEach { method ->
            if (!method.isAnnotationPresent(Subscribe::class.java)) return@forEach

            val eventType = method.parameterTypes.singleOrNull()
            if (eventType == null || !LuxEvent::class.java.isAssignableFrom(eventType)) {
                logger.warn(
                    "Ignored @Subscribe method '{}.{}': it needs exactly one parameter, a LuxEvent type",
                    listener.javaClass.name, method.name
                )
                return@forEach
            }

            method.isAccessible = true
            val handler = Handler(listener, method, "${listener::class.simpleName}.${method.name}") { event ->
                try {
                    method.invoke(listener, event)
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
            }
            add(eventType.asSubclass(LuxEvent::class.java), handler)
        }
    }

    /**
     * Calls [listener] for every event of exactly the class [type], not of subclasses.
     *
     * Functions and @Subscribe methods run in the order they were registered. An error thrown by
     * [listener] is only logged, and the other listeners still run.
     *
     * @return A handle that stops the calls.
     */
    fun <T : LuxEvent> subscribe(type: Class<T>, listener: Consumer<T>): EventSubscription {
        val handler = Handler(listener, null, listener.javaClass.name) { listener.accept(type.cast(it)) }
        add(type, handler)
        return EventSubscription { listeners[type]?.remove(handler) }
    }

    /**
     * Calls [listener] for every event of exactly the class [T], not of subclasses.
     *
     * Functions and @Subscribe methods run in the order they were registered. An error thrown by
     * [listener] is only logged, and the other listeners still run.
     *
     * @return A handle that stops the calls.
     */
    inline fun <reified T : LuxEvent> subscribe(noinline listener: (T) -> Unit): EventSubscription =
        subscribe(T::class.java, Consumer { listener(it) })

    /**
     * Unregisters a specific listener object from all events.
     */
    fun unregister(listener: Any) {
        listeners.values.forEach { list ->
            list.removeIf { it.owner == listener }
        }
    }

    /**
     * Dispatches an event to all registered listeners listening for this specific event type.
     */
    fun fire(event: LuxEvent) {
        val eventClass = event.javaClass
        listeners[eventClass]?.forEach { handler ->
            try {
                handler.call(event)
            } catch (e: Throwable) {
                logger.error("Listener '{}' threw while handling {}", handler.name, eventClass.simpleName, e)
            }
        }
    }

    /**
     * Clears all registered listeners.
     * Highly recommended for unit testing teardowns.
     */
    fun clear() {
        listeners.clear()
    }

    private fun add(type: Class<out LuxEvent>, handler: Handler) {
        listeners.compute(type) { _, current ->
            val list = current ?: CopyOnWriteArrayList()
            val known = handler.method != null &&
                list.any { it.owner === handler.owner && it.method == handler.method }
            if (!known) list.add(handler)
            list
        }
    }
}
