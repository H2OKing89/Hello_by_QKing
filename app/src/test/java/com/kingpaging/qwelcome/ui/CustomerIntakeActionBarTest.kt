package com.kingpaging.qwelcome.ui

import android.os.Build
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Legacy graphics does not measure the bundled fonts and misses one-pixel layout failures.
@Config(sdk = [Build.VERSION_CODES.Q, Build.VERSION_CODES.VANILLA_ICE_CREAM])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CustomerIntakeActionBarTest : CustomerIntakeActionBarChecks()
