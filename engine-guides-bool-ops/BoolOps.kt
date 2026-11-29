import ly.img.engine.BooleanOperation
import ly.img.engine.Color
import ly.img.engine.CombineOptions
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.ShapeType
import ly.img.engine.SizeMode

data class BoolOps(
    val mergeShapeType: String,
    val modeAfterCombine: String,
    val widthModeAfterCombine: SizeMode,
    val heightModeAfterCombine: SizeMode,
    val partsAfterCombine: Int,
    val addedParts: Int,
    val partsAfterAdd: Int,
    val releasedBlocks: Int,
    val partsAfterRelease: Int,
    val isCombinationAfterFlatten: Boolean,
    val shapeTypeAfterFlatten: String,
    val convertedType: String,
)

suspend fun combineShapes(engine: Engine): BoolOps {
    val scene = engine.scene.create()

    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val circle1 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(circle1, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(circle1, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = circle1,
        color = Color.fromRGBA(r = 1F, g = 0.4F, b = 0.4F, a = 1F),
    )
    engine.block.setPositionX(circle1, value = 90F)
    engine.block.setPositionY(circle1, value = 70F)
    engine.block.setWidth(circle1, value = 96F)
    engine.block.setHeight(circle1, value = 96F)
    engine.block.appendChild(parent = page, child = circle1)

    val circle2 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(circle2, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(circle2, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = circle2,
        color = Color.fromRGBA(r = 0.4F, g = 1F, b = 0.4F, a = 1F),
    )
    engine.block.setPositionX(circle2, value = 162F)
    engine.block.setPositionY(circle2, value = 70F)
    engine.block.setWidth(circle2, value = 96F)
    engine.block.setHeight(circle2, value = 96F)
    engine.block.appendChild(parent = page, child = circle2)

    val circle3 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(circle3, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(circle3, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = circle3,
        color = Color.fromRGBA(r = 0.4F, g = 0.4F, b = 1F, a = 1F),
    )
    engine.block.setPositionX(circle3, value = 126F)
    engine.block.setPositionY(circle3, value = 130F)
    engine.block.setWidth(circle3, value = 120F)
    engine.block.setHeight(circle3, value = 120F)
    engine.block.appendChild(parent = page, child = circle3)

    // highlight-android-check-combinability
    val unionBlocks = listOf(circle1, circle2, circle3)
    val canCombineUnion = engine.block.isCombinable(unionBlocks)
    check(canCombineUnion) { "Choose graphic or text blocks that can be combined." }
    // highlight-android-check-combinability

    // highlight-android-combine-union
    val unionResult = engine.block.combine(
        blocks = unionBlocks,
        op = BooleanOperation.UNION,
    )
    // highlight-android-combine-union
    check(engine.block.isValid(unionResult))

    val imageBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(imageBlock, shape = engine.block.createShape(ShapeType.Rect))
    val imageFill = engine.block.createFill(FillType.Image)
    engine.block.setString(
        block = imageFill,
        property = "fill/image/imageFileURI",
        value = "https://img.ly/static/ubq_samples/sample_1.jpg",
    )
    engine.block.setFill(block = imageBlock, fill = imageFill)
    engine.block.setPositionX(imageBlock, value = 450F)
    engine.block.setPositionY(imageBlock, value = 70F)
    engine.block.setWidth(imageBlock, value = 260F)
    engine.block.setHeight(imageBlock, value = 170F)
    engine.block.appendChild(parent = page, child = imageBlock)

    val textBlock = engine.block.create(DesignBlockType.Text)
    engine.block.replaceText(block = textBlock, text = "CUTOUT")
    engine.block.setTextFontSize(block = textBlock, fontSize = 88F)
    engine.block.setPositionX(textBlock, value = 468F)
    engine.block.setPositionY(textBlock, value = 115F)
    engine.block.setWidth(textBlock, value = 224F)
    engine.block.setHeight(textBlock, value = 80F)
    engine.block.appendChild(parent = page, child = textBlock)

    // highlight-android-combine-difference
    engine.block.sendToBack(imageBlock)
    // Load the image fill and text font resources before combining.
    engine.block.forceLoadResources(listOf(imageBlock, textBlock))
    val differenceBlocks = listOf(imageBlock, textBlock)
    check(engine.block.isCombinable(differenceBlocks))
    val differenceResult = engine.block.combine(
        blocks = differenceBlocks,
        op = BooleanOperation.DIFFERENCE,
    )
    // highlight-android-combine-difference
    check(engine.block.isValid(differenceResult))

    val intersectionCircle1 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(
        intersectionCircle1,
        shape = engine.block.createShape(ShapeType.Ellipse),
    )
    engine.block.setFill(intersectionCircle1, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = intersectionCircle1,
        color = Color.fromRGBA(r = 1F, g = 0.55F, b = 0.12F, a = 1F),
    )
    engine.block.setPositionX(intersectionCircle1, value = 130F)
    engine.block.setPositionY(intersectionCircle1, value = 385F)
    engine.block.setWidth(intersectionCircle1, value = 150F)
    engine.block.setHeight(intersectionCircle1, value = 150F)
    engine.block.appendChild(parent = page, child = intersectionCircle1)

    val intersectionCircle2 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(
        intersectionCircle2,
        shape = engine.block.createShape(ShapeType.Ellipse),
    )
    engine.block.setFill(intersectionCircle2, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = intersectionCircle2,
        color = Color.fromRGBA(r = 0.12F, g = 0.74F, b = 0.92F, a = 1F),
    )
    engine.block.setPositionX(intersectionCircle2, value = 220F)
    engine.block.setPositionY(intersectionCircle2, value = 385F)
    engine.block.setWidth(intersectionCircle2, value = 150F)
    engine.block.setHeight(intersectionCircle2, value = 150F)
    engine.block.appendChild(parent = page, child = intersectionCircle2)

    // highlight-android-combine-intersection
    val intersectionBlocks = listOf(intersectionCircle1, intersectionCircle2)
    check(engine.block.isCombinable(intersectionBlocks))
    val intersectionResult = engine.block.combine(
        blocks = intersectionBlocks,
        op = BooleanOperation.INTERSECTION,
    )
    // highlight-android-combine-intersection
    check(engine.block.isValid(intersectionResult))

    val xorCircle1 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(xorCircle1, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(xorCircle1, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = xorCircle1,
        color = Color.fromRGBA(r = 0.12F, g = 0.74F, b = 0.92F, a = 1F),
    )
    engine.block.setPositionX(xorCircle1, value = 470F)
    engine.block.setPositionY(xorCircle1, value = 380F)
    engine.block.setWidth(xorCircle1, value = 150F)
    engine.block.setHeight(xorCircle1, value = 150F)
    engine.block.appendChild(parent = page, child = xorCircle1)

    val xorCircle2 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(xorCircle2, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(xorCircle2, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = xorCircle2,
        color = Color.fromRGBA(r = 0.12F, g = 0.74F, b = 0.92F, a = 1F),
    )
    engine.block.setPositionX(xorCircle2, value = 560F)
    engine.block.setPositionY(xorCircle2, value = 380F)
    engine.block.setWidth(xorCircle2, value = 150F)
    engine.block.setHeight(xorCircle2, value = 150F)
    engine.block.appendChild(parent = page, child = xorCircle2)

    // highlight-android-combine-xor
    val xorBlocks = listOf(xorCircle1, xorCircle2)
    check(engine.block.isCombinable(xorBlocks))
    val xorResult = engine.block.combine(
        blocks = xorBlocks,
        op = BooleanOperation.XOR,
    )
    // highlight-android-combine-xor
    check(engine.block.isValid(xorResult))

    // The second page holds the Merge and the editable combination
    val secondPage = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(secondPage, value = 800F)
    engine.block.setHeight(secondPage, value = 600F)
    engine.block.appendChild(parent = scene, child = secondPage)

    val mergeCircle1 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(mergeCircle1, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(mergeCircle1, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = mergeCircle1,
        color = Color.fromRGBA(r = 0.4F, g = 0.4F, b = 1F, a = 1F),
    )
    engine.block.setPositionX(mergeCircle1, value = 90F)
    engine.block.setPositionY(mergeCircle1, value = 70F)
    engine.block.setWidth(mergeCircle1, value = 150F)
    engine.block.setHeight(mergeCircle1, value = 150F)
    engine.block.appendChild(parent = secondPage, child = mergeCircle1)

    val mergeCircle2 = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(mergeCircle2, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(mergeCircle2, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = mergeCircle2,
        color = Color.fromRGBA(r = 0.4F, g = 0.4F, b = 1F, a = 1F),
    )
    engine.block.setPositionX(mergeCircle2, value = 180F)
    engine.block.setPositionY(mergeCircle2, value = 70F)
    engine.block.setWidth(mergeCircle2, value = 150F)
    engine.block.setHeight(mergeCircle2, value = 150F)
    engine.block.appendChild(parent = secondPage, child = mergeCircle2)

    // highlight-android-combine-merge
    val mergeBlocks = listOf(mergeCircle1, mergeCircle2)
    check(engine.block.isCombinable(mergeBlocks))
    val mergeResult = engine.block.combine(
        blocks = mergeBlocks,
        op = BooleanOperation.MERGE,
    )
    // highlight-android-combine-merge
    val mergeShapeType = engine.block.getType(requireNotNull(engine.block.getShape(mergeResult)))

    val editableCircle = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(editableCircle, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(editableCircle, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = editableCircle,
        color = Color.fromRGBA(r = 1F, g = 0.4F, b = 0.4F, a = 1F),
    )
    engine.block.setPositionX(editableCircle, value = 450F)
    engine.block.setPositionY(editableCircle, value = 70F)
    engine.block.setWidth(editableCircle, value = 200F)
    engine.block.setHeight(editableCircle, value = 200F)
    engine.block.appendChild(parent = secondPage, child = editableCircle)

    val editableSquare = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(editableSquare, shape = engine.block.createShape(ShapeType.Rect))
    engine.block.setFill(editableSquare, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(
        block = editableSquare,
        color = Color.fromRGBA(r = 0.4F, g = 0.4F, b = 1F, a = 1F),
    )
    engine.block.setPositionX(editableSquare, value = 570F)
    engine.block.setPositionY(editableSquare, value = 190F)
    engine.block.setWidth(editableSquare, value = 120F)
    engine.block.setHeight(editableSquare, value = 120F)
    engine.block.appendChild(parent = secondPage, child = editableSquare)

    // highlight-android-combine-editable
    val editableBlocks = listOf(editableCircle, editableSquare)
    check(engine.block.isCombinable(editableBlocks))
    val combination = engine.block.combine(
        blocks = editableBlocks,
        op = BooleanOperation.UNION,
        options = CombineOptions(editable = true),
    )
    check(engine.block.isCombination(combination))

    // One part for each block, bottom first
    val compound = requireNotNull(engine.block.getShape(combination))
    val parts = engine.block.getSubshapes(compound)
    // highlight-android-combine-editable
    val modeAfterCombine = engine.block.getEnum(block = compound, property = "shape/compound/mode")
    // highlight-android-fit-frame
    // SizeMode.AUTO on both axes
    val widthModeAfterCombine = engine.block.getWidthMode(combination)
    val heightModeAfterCombine = engine.block.getHeightMode(combination)
    // highlight-android-fit-frame

    // highlight-android-change-operation
    // Cut the square out of the circle
    engine.block.setEnum(block = compound, property = "shape/compound/mode", value = "Subtract")
    // highlight-android-change-operation

    val dot = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(dot, shape = engine.block.createShape(ShapeType.Ellipse))
    engine.block.setFill(dot, fill = engine.block.createFill(FillType.Color))
    engine.block.setPositionX(dot, value = 490F)
    engine.block.setPositionY(dot, value = 110F)
    engine.block.setWidth(dot, value = 50F)
    engine.block.setHeight(dot, value = 50F)
    engine.block.appendChild(parent = secondPage, child = dot)

    // highlight-android-add-to-combination
    val addedParts = engine.block.addToCombination(block = combination, blocks = listOf(dot))
    // highlight-android-add-to-combination
    val partsAfterAdd = engine.block.getSubshapes(compound).size

    // highlight-android-release-combination
    val released = engine.block.releaseCombination(block = combination, parts = addedParts)
    // highlight-android-release-combination
    val partsAfterRelease = engine.block.getSubshapes(compound).size

    // highlight-android-flatten-combination
    engine.block.flattenCombination(combination)
    // highlight-android-flatten-combination
    val isCombinationAfterFlatten = engine.block.isCombination(combination)
    val shapeTypeAfterFlatten = engine.block.getType(requireNotNull(engine.block.getShape(combination)))

    // highlight-android-convert-to-shape
    engine.block.setStrokeEnabled(combination, enabled = true)
    engine.block.setStrokeWidth(combination, width = 6F)
    engine.block.setStrokeColor(combination, Color.fromRGBA(r = 0.1F, g = 0.1F, b = 0.1F, a = 1F))
    check(engine.block.isConvertibleToShape(combination))
    // The fill and the stroke differ, so the result is a group of two shapes
    val outlined = engine.block.convertToShape(combination)
    // highlight-android-convert-to-shape

    return BoolOps(
        mergeShapeType = mergeShapeType,
        modeAfterCombine = modeAfterCombine,
        widthModeAfterCombine = widthModeAfterCombine,
        heightModeAfterCombine = heightModeAfterCombine,
        partsAfterCombine = parts.size,
        addedParts = addedParts.size,
        partsAfterAdd = partsAfterAdd,
        releasedBlocks = released.size,
        partsAfterRelease = partsAfterRelease,
        isCombinationAfterFlatten = isCombinationAfterFlatten,
        shapeTypeAfterFlatten = shapeTypeAfterFlatten,
        convertedType = engine.block.getType(outlined),
    )
}
