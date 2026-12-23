package com.edmsplus.mobile.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.modules.SerializersModuleCollector

@OptIn(ExperimentalSerializationApi::class)
class AllKeysRegisteredTest {
    @Test
    fun everyDeclaredKeyIsRegisteredForSerialization() {
        val declared = leaves(EdmsKey::class).toSet()
        val registered = mutableSetOf<KClass<*>>()
        NavKeySerializersModule.dumpTo(object : SerializersModuleCollector {
            override fun <T : Any> contextual(kClass: KClass<T>, serializer: KSerializer<T>) = Unit

            override fun <T : Any> contextual(
                kClass: KClass<T>,
                provider: (typeArgumentsSerializers: List<KSerializer<*>>) -> KSerializer<*>,
            ) = Unit

            override fun <Base : Any, Sub : Base> polymorphic(
                baseClass: KClass<Base>,
                actualClass: KClass<Sub>,
                actualSerializer: KSerializer<Sub>,
            ) {
                assertEquals<KClass<*>>(NavKey::class, baseClass)
                registered += actualClass
            }

            override fun <Base : Any> polymorphicDefaultSerializer(
                baseClass: KClass<Base>,
                defaultSerializerProvider: (value: Base) -> kotlinx.serialization.SerializationStrategy<Base>?,
            ) = Unit

            override fun <Base : Any> polymorphicDefaultDeserializer(
                baseClass: KClass<Base>,
                defaultDeserializerProvider: (className: String?) -> kotlinx.serialization.DeserializationStrategy<Base>?,
            ) = Unit
        })

        assertTrue(declared.isNotEmpty())
        assertEquals(emptySet<KClass<*>>(), declared - registered, "Keys missing from NavKeySerializersModule")
        assertEquals(emptySet<KClass<*>>(), registered - declared, "Registered classes that are not EdmsKeys")
    }

    private fun leaves(type: KClass<*>): List<KClass<*>> =
        if (type.isSealed) type.sealedSubclasses.flatMap(::leaves) else listOf(type)
}
