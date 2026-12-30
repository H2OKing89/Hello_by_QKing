package com.kingpaging.qwelcome.data

/**
 * Marker ID for new templates being created (not yet persisted).
 * Uses a dedicated sentinel value that cannot collide with real UUIDs.
 */
const val NEW_TEMPLATE_ID = "__new__"

/** Count Unicode code points so the name limit never splits a UTF-16 surrogate pair. */
internal const val MAX_TEMPLATE_NAME_LENGTH = 50
