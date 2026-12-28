package com.novaco.luxapi.commons.event

import org.slf4j.LoggerFactory
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The central dispatcher for the cross-platform event system.
 * Handles the registration of listeners and the broadcasting of events.
 */
object EventBus {

    private val logger = LoggerFactory.getLogger(EventBus::class.java)
    private val listeners = ConcurrentHashMap<Class<out LuxEvent>, MutableList<Pair<Any, Method>>>()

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
            listeners.compute(eventType.asSubclass(LuxEvent::class.java)) { _, current ->
                val list = current ?: CopyOnWriteArrayList()
                if (list.none { it.first === listener && it.second == method }) list.add(Pair(listener, method))
                list
            }
        }
    }

    /**
     * Unregisters a specific listener object from all events.
     */
    fun unregister(listener: Any) {
        listeners.values.forEach { list ->
            list.removeIf { it.first == listener }
        }
    }

    /**
     * Dispatches an event to all registered listeners listening for this specific event type.
     */
    fun fire(event: LuxEvent) {
        val eventClass = event.javaClass
        listeners[eventClass]?.forEach { (instance, method) ->
            try {
                method.invoke(instance, event)
            } catch (e: InvocationTargetException) {
                logger.error("Listener '{}.{}' threw while handling {}", instance::class.simpleName, method.name, eventClass.simpleName, e.targetException)
            } catch (e: IllegalAccessException) {
                logger.error("Listener '{}.{}' threw while handling {}", instance::class.simpleName, method.name, eventClass.simpleName, e)
            } catch (e: IllegalArgumentException) {
                logger.error("Listener '{}.{}' threw while handling {}", instance::class.simpleName, method.name, eventClass.simpleName, e)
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
}