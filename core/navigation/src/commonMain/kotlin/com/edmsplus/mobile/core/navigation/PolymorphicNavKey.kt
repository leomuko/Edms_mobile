package com.edmsplus.mobile.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.PolymorphicSerializer

/** Serializer for "any registered key", for tests and for storing a key outside a back stack. */
val PolymorphicNavKey = PolymorphicSerializer(NavKey::class)
