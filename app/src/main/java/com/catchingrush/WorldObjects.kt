package com.catchingrush

object WorldObjects {

    fun shapesFor(world: World): List<RodShape> = when (world) {
        World.ROD -> listOf(
            RodShape.ROD
        )

        World.MONKEY -> listOf(
            RodShape.MANGO, RodShape.BANANA, RodShape.APPLE,
            RodShape.ORANGE, RodShape.STRAWBERRY, RodShape.WATERMELON
        )
        World.CHEF -> listOf(
            RodShape.SUSHI, RodShape.CARROT, RodShape.CORN,
            RodShape.BREAD, RodShape.CAPSICUM, RodShape.CUPCAKE
        )

        World.MIXED ->listOf(
            RodShape.CANDLE, RodShape.WOOD, RodShape.BOTTLE, RodShape.PENCIL
        )
    }

    // WorldObjects.kt
    fun representativeShape(world: World): RodShape = when (world) {
        World.MIXED -> RodShape.CANDLE   // or WOOD/BOTTLE/PENCIL — pick one
        else -> defaultShape(world)
    }

    fun defaultShape(world: World): RodShape = shapesFor(world).first()

    /** True if the shape is rendered via an SVG drawable (not drawn code). */
    fun isSvgShape(shape: RodShape): Boolean = when (shape) {
        RodShape.MANGO, RodShape.BANANA, RodShape.APPLE,
        RodShape.ORANGE, RodShape.STRAWBERRY, RodShape.WATERMELON,
        RodShape.CANDLE, RodShape.WOOD, RodShape.BOTTLE, RodShape.PENCIL,
        RodShape.SUSHI, RodShape.CARROT, RodShape.CORN,
        RodShape.BREAD, RodShape.CAPSICUM, RodShape.CUPCAKE -> true
        else -> false
    }

    fun svgResId(shape: RodShape): Int? = when (shape) {
        // Monkey World
        RodShape.MANGO -> R.drawable.shape_mango
        RodShape.BANANA -> R.drawable.shape_banana
        RodShape.APPLE -> R.drawable.shape_apple
        RodShape.ORANGE -> R.drawable.shape_orange
        RodShape.STRAWBERRY -> R.drawable.shape_strawberry
        RodShape.WATERMELON -> R.drawable.shape_watermelon
        RodShape.GRAPES -> R.drawable.shape_grapes
        RodShape.PINEAPPLE -> R.drawable.shape_pineapple

        RodShape.CANDLE-> R.drawable.shape_candle
        RodShape.WOOD-> R.drawable.shape_wood
        RodShape.BOTTLE->R.drawable.shape_bottle
        RodShape.PENCIL-> R.drawable.shape_pencil


        // Chef World
        RodShape.SUSHI -> R.drawable.shape_sushi
        RodShape.CARROT -> R.drawable.shape_carrot
        RodShape.CORN -> R.drawable.shape_corn
        RodShape.BREAD -> R.drawable.shape_bread
        RodShape.CAPSICUM -> R.drawable.shape_capcicum
        RodShape.CUPCAKE -> R.drawable.shape_cupcake
        else -> null
    }
}