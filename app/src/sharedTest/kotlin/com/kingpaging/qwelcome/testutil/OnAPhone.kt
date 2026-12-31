package com.kingpaging.qwelcome.testutil

import android.os.Build
import org.junit.Assume.assumeFalse

/** Skip checks that need a real Android window, keyboard or accessibility service. */
fun onlyOnAPhone(why: String) = assumeFalse(why, Build.FINGERPRINT == "robolectric")
