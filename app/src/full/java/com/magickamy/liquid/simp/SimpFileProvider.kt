package com.magickamy.liquid.simp

import androidx.core.content.FileProvider

/** Separate class so it does not collide with the updater's FileProvider in the merged manifest. */
class SimpFileProvider : FileProvider()
