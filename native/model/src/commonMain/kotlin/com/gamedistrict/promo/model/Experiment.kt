package com.gamedistrict.promo.model

enum class IconPosition { TopRight, TopLeft, BottomRight, BottomLeft }

data class Variant(val name: String, val weight: Int, val iconPosition: IconPosition)

data class Experiment(val id: String, val variants: List<Variant>)
