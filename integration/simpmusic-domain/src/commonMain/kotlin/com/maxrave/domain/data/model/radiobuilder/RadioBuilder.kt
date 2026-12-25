/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 *
 * Licensed under the GNU General Public License v3.0 with additional terms
 * under section 7 (see the LICENSE file). In short:
 * - Do not use this code in closed-source or non-GPL software. Any software
 *   that includes it and is distributed must be released, with its full
 *   source code, under the GPL v3.
 * - Keep this notice intact and show "Based on SimpMusic by maxrave-dev"
 *   in the app's About or Credits screen.
 * - Give modified versions a different name, application ID and icon, and do
 *   not use the SimpMusic name or logo.
 * - Do not use this code to train, fine-tune or evaluate AI models.
 *
 * Violations will be reported, including DMCA takedown notices to the
 * hosting service or app store.
 */
package com.maxrave.domain.data.model.radiobuilder

/**
 * YouTube Music's radio builder: pick seeds, then tune the radio. Every label comes from YouTube in
 * the request's language, so the app adds no text of its own to either page.
 */
data class RadioBuilder(
    val title: String,
    val tuneLabel: String?,
    val tuningTitle: String?,
    val doneLabel: String?,
    val seeds: List<RadioSeed>,
    val sections: List<RadioTuningSection>,
    val related: Map<String, List<RadioSeed>> = emptyMap(),
)
data class RadioSeed(
    val title: String,
    val thumbnail: String?,
    val token: String,
    val kind: RadioSeedKind,
    val subtitle: String? = null,
)
enum class RadioSeedKind { ARTIST, SONG, GENRE }
data class RadioTuningSection(
    val title: String,
    val style: RadioTuningStyle,
    val groups: List<RadioChipGroup>,
)
enum class RadioTuningStyle { SEGMENTED, CIRCLES, CHIPS }
data class RadioChipGroup(
    val required: Boolean,
    val chips: List<RadioChip>,
    val initialChipId: String?,
)
data class RadioChip(
    val label: String,
    val id: String,
    val icon: RadioChipIcon? = null,
)
enum class RadioChipIcon { FAMILIAR, BLEND, DISCOVER }
