package com.example.model

import androidx.compose.runtime.Immutable
import java.util.Collections

@Immutable
class StableList<out T> private constructor(
    private val delegate: List<T>,
) : AbstractList<T>(), RandomAccess {
    override val size: Int
        get() = delegate.size

    override fun get(index: Int): T = delegate[index]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other is StableList<*>) return delegate == other.delegate
        return super.equals(other)
    }

    override fun hashCode(): Int = delegate.hashCode()

    companion object {
        private val EMPTY = StableList<Nothing>(emptyList())

        @Suppress("UNCHECKED_CAST")
        fun <T> empty(): StableList<T> = EMPTY as StableList<T>

        fun <T> from(source: List<T>): StableList<T> {
            if (source.isEmpty()) return empty()
            if (source is StableList<T>) return source
            return StableList(Collections.unmodifiableList(ArrayList(source)))
        }
    }
}

@Immutable
class StableMap<K, out V> private constructor(
    private val delegate: Map<K, V>,
) : AbstractMap<K, V>() {
    override val entries: Set<Map.Entry<K, V>>
        get() = delegate.entries

    override val size: Int
        get() = delegate.size

    override fun containsKey(key: K): Boolean = delegate.containsKey(key)

    override operator fun get(key: K): V? = delegate[key]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other is StableMap<*, *>) return delegate == other.delegate
        return super.equals(other)
    }

    override fun hashCode(): Int = delegate.hashCode()

    companion object {
        private val EMPTY = StableMap<Any?, Nothing>(emptyMap())

        @Suppress("UNCHECKED_CAST")
        fun <K, V> empty(): StableMap<K, V> = EMPTY as StableMap<K, V>

        fun <K, V> from(source: Map<K, V>): StableMap<K, V> {
            if (source.isEmpty()) return empty()
            if (source is StableMap<K, V>) return source
            return StableMap(Collections.unmodifiableMap(LinkedHashMap(source)))
        }
    }
}

fun <T> List<T>.toStableList(): StableList<T> = StableList.from(this)

fun <K, V> Map<K, V>.toStableMap(): StableMap<K, V> = StableMap.from(this)
