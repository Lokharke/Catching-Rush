package com.catchingrush

object MonkeyMode {
    val fruits = listOf(
        RodShape.MANGO,
        RodShape.BANANA,
        RodShape.APPLE,
        RodShape.ORANGE,
        RodShape.GRAPES,
        RodShape.WATERMELON,
        RodShape.PINEAPPLE,
        RodShape.STRAWBERRY
    )
    fun randomFruit(): RodShape = fruits.random()
}