/*
 * Why: size_t, CFIndex and CGFloat are 32 bits on the Apple Watch's arm64_32 and 64 on the other Apple targets; each
 * call converts them (convert(), toCGFloat()) where the code is compiled for one target.
 */
@file:OptIn(UnsafeNumber::class)

package com.quare.blitzsplit.core.provider.image

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CValue
import kotlinx.cinterop.DoubleVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.UnsafeNumber
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataCreateMutable
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFNumberGetValue
import platform.CoreFoundation.CFNumberRef
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFNumberDoubleType
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreGraphics.CGAffineTransformMake
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextConcatCTM
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextScaleCTM
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGContextTranslateCTM
import platform.CoreGraphics.CGFloat
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGInterpolationHigh
import platform.ImageIO.CGImageDestinationAddImage
import platform.ImageIO.CGImageDestinationCreateWithData
import platform.ImageIO.CGImageDestinationFinalize
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateThumbnailAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.ImageIO.CGImageSourceRef
import platform.ImageIO.kCGImageDestinationLossyCompressionQuality
import platform.ImageIO.kCGImagePropertyPixelHeight
import platform.ImageIO.kCGImagePropertyPixelWidth
import platform.ImageIO.kCGImageSourceCreateThumbnailFromImageAlways
import platform.ImageIO.kCGImageSourceCreateThumbnailWithTransform
import platform.ImageIO.kCGImageSourceThumbnailMaxPixelSize

private const val JPEG_TYPE = "public.jpeg"
private const val BITS_PER_COMPONENT = 8
private const val PERCENT = 100.0

internal actual fun createAvatarImageEncoder(): AvatarImageEncoder = AppleAvatarImageEncoder()

internal actual fun createBillImageEncoder(): BillImageEncoder = AppleBillImageEncoder()

internal actual fun createBillCropEncoder(): BillCropEncoder = AppleBillCropEncoder()

// Why: ImageIO and Core Graphics exist on iOS and macOS alike, so one encoder serves both.
internal class AppleAvatarImageEncoder : AvatarImageEncoder {
    @OptIn(ExperimentalForeignApi::class)
    override suspend fun invoke(
        source: ByteArray,
        transform: CropTransform,
    ): ByteArray = withContext(Dispatchers.IO) {
        val square =
            createCrop(
                source = source,
                transform = transform,
                outputWidth = AVATAR_SIZE_PX,
                outputHeight = AVATAR_SIZE_PX,
            )
        square.toJpeg(AVATAR_JPEG_QUALITY).also { CGImageRelease(square) }
    }
}

internal class AppleBillCropEncoder : BillCropEncoder {
    @OptIn(ExperimentalForeignApi::class)
    override suspend fun invoke(
        source: ByteArray,
        transform: CropTransform,
        width: Int,
        height: Int,
    ): BillImage = withContext(Dispatchers.IO) {
        val square = createCrop(
            source = source,
            transform = transform,
            outputWidth = width,
            outputHeight = height,
        )
        // Why: released also when no quality fits the limit, which throws.
        try {
            BillImage(
                jpeg = encodeUnderLimit(square::toJpeg),
                width = width,
                height = height,
            )
        } finally {
            CGImageRelease(square)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun createCrop(
    source: ByteArray,
    transform: CropTransform,
    outputWidth: Int,
    outputHeight: Int,
): CGImageRef = withImageSource(source) { imageSource, width, height ->
    // Why: decoded whole and upright, since the transform is in the photo's own pixels.
    val upright = imageSource.createUprightThumbnail(maxOf(width, height)) ?: throw UnsupportedImageException()
    val framed = upright.createFramed(
        transform = transform,
        widthPx = outputWidth,
        heightPx = outputHeight,
    )
    CGImageRelease(upright)
    framed ?: throw UnsupportedImageException()
}

/*
 * Why: the `widthPx` by `heightPx` pixels the editor framed (a square, or a bill's whole photo turned), on white. Core
 * Graphics draws y up, so the context flips the output's y and the photo's around the editor's transform, which has y
 * down on both.
 */
@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun CGImageRef.createFramed(
    transform: CropTransform,
    widthPx: Int,
    heightPx: Int,
): CGImageRef? {
    val outputWidth = widthPx.toDouble()
    val outputHeight = heightPx.toDouble()
    val photoHeight = CGImageGetHeight(this).toDouble()
    val colorSpace = CGColorSpaceCreateDeviceRGB()
    val context = CGBitmapContextCreate(
        data = null,
        width = widthPx.convert(),
        height = heightPx.convert(),
        bitsPerComponent = BITS_PER_COMPONENT.convert(),
        bytesPerRow = 0u,
        space = colorSpace,
        bitmapInfo = CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
    )
    CGColorSpaceRelease(colorSpace)
    context ?: return null
    CGContextSetInterpolationQuality(context, kCGInterpolationHigh)
    context.fillWhite(outputWidth, outputHeight)
    // Why: each call applies before the ones above it, so a point of the image goes up the list.
    CGContextTranslateCTM(context, 0.0.toCGFloat(), outputHeight.toCGFloat())
    CGContextScaleCTM(context, 1.0.toCGFloat(), (-1.0).toCGFloat())
    CGContextConcatCTM(
        context,
        CGAffineTransformMake(
            a = transform.scaleX.toCGFloat(),
            b = transform.skewY.toCGFloat(),
            c = transform.skewX.toCGFloat(),
            d = transform.scaleY.toCGFloat(),
            tx = transform.translateX.toCGFloat(),
            ty = transform.translateY.toCGFloat(),
        ),
    )
    CGContextTranslateCTM(context, 0.0.toCGFloat(), photoHeight.toCGFloat())
    CGContextScaleCTM(context, 1.0.toCGFloat(), (-1.0).toCGFloat())
    CGContextDrawImage(context, createRect(CGImageGetWidth(this).toDouble(), photoHeight), this)
    return CGBitmapContextCreateImage(context).also { CGContextRelease(context) }
}

@OptIn(ExperimentalForeignApi::class)
internal class AppleBillImageEncoder : BillImageEncoder {
    override suspend fun invoke(source: ByteArray): BillImage = withContext(Dispatchers.IO) { encode(source) }

    private fun encode(source: ByteArray): BillImage = withImageSource(source) { imageSource, width, height ->
        // Why: the thumbnail is the whole photo upright, downsampled while decoding to the bucket's longest side.
        val upright = imageSource.createUprightThumbnail(minOf(BILL_IMAGE_MAX_SIDE_PX, maxOf(width, height)))
            ?: throw UnsupportedImageException()
        val outputWidth = CGImageGetWidth(upright).toInt()
        val outputHeight = CGImageGetHeight(upright).toInt()
        val flat = upright.createOnWhite(
            width = outputWidth,
            height = outputHeight,
            at = createRect(outputWidth.toDouble(), outputHeight.toDouble()),
        )
        CGImageRelease(upright)
        flat ?: throw UnsupportedImageException()
        // Why: released also when no quality fits the limit, which throws.
        try {
            BillImage(
                jpeg = encodeUnderLimit(flat::toJpeg),
                width = outputWidth,
                height = outputHeight,
            )
        } finally {
            CGImageRelease(flat)
        }
    }
}

// Why: the picked file's decoder and its size in pixels, released once the block is done with them.
@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private inline fun <T> withImageSource(
    source: ByteArray,
    block: (imageSource: CGImageSourceRef, width: Int, height: Int) -> T,
): T {
    if (source.isEmpty()) throw UnsupportedImageException()
    val data = source.toCFData()
    val imageSource = CGImageSourceCreateWithData(data, null)
    try {
        imageSource ?: throw UnsupportedImageException()
        val properties = CGImageSourceCopyPropertiesAtIndex(imageSource, 0u, null) ?: throw UnsupportedImageException()
        val width = properties.getIntValue(kCGImagePropertyPixelWidth)
        val height = properties.getIntValue(kCGImagePropertyPixelHeight)
        CFRelease(properties)
        if (width <= 0 || height <= 0) throw UnsupportedImageException()
        return block(imageSource, width, height)
    } finally {
        CFRelease(imageSource)
        CFRelease(data)
    }
}

/*
 * Why: the thumbnail API decodes HEIC, applies the EXIF rotation and downsamples while decoding, its longest side at
 * most the size given.
 */
@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun CGImageSourceRef.createUprightThumbnail(maxPixelSize: Int): CGImageRef? = memScoped {
    val size = alloc<IntVar>().apply { value = maxPixelSize }
    val sizeNumber = CFNumberCreate(null, kCFNumberIntType, size.ptr)
    val options = createMutableDictionary()
    CFDictionarySetValue(options, kCGImageSourceCreateThumbnailFromImageAlways, kCFBooleanTrue)
    CFDictionarySetValue(options, kCGImageSourceCreateThumbnailWithTransform, kCFBooleanTrue)
    CFDictionarySetValue(options, kCGImageSourceThumbnailMaxPixelSize, sizeNumber)
    CGImageSourceCreateThumbnailAtIndex(this@createUprightThumbnail, 0u, options).also {
        CFRelease(options)
        CFRelease(sizeNumber)
    }
}

// Why: JPEG has no alpha, so transparent pixels land on white instead of black.
@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun CGImageRef.createOnWhite(
    width: Int,
    height: Int,
    at: CValue<CGRect>,
): CGImageRef? {
    val colorSpace = CGColorSpaceCreateDeviceRGB()
    val context = CGBitmapContextCreate(
        data = null,
        width = width.convert(),
        height = height.convert(),
        bitsPerComponent = BITS_PER_COMPONENT.convert(),
        bytesPerRow = 0u,
        space = colorSpace,
        bitmapInfo = CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
    )
    CGColorSpaceRelease(colorSpace)
    context ?: return null
    CGContextSetInterpolationQuality(context, kCGInterpolationHigh)
    context.fillWhite(width.toDouble(), height.toDouble())
    CGContextDrawImage(context, at, this)
    return CGBitmapContextCreateImage(context).also { CGContextRelease(context) }
}

@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun CGImageRef.toJpeg(quality: Int): ByteArray = memScoped {
    val output = CFDataCreateMutable(null, 0) ?: throw UnsupportedImageException()
    val type = CFStringCreateWithCString(null, JPEG_TYPE, kCFStringEncodingUTF8)
    val qualityValue = alloc<DoubleVar>().apply { value = quality / PERCENT }
    val qualityNumber = CFNumberCreate(null, kCFNumberDoubleType, qualityValue.ptr)
    val properties = createMutableDictionary()
    CFDictionarySetValue(properties, kCGImageDestinationLossyCompressionQuality, qualityNumber)
    try {
        val destination = CGImageDestinationCreateWithData(output, type, 1u, null)
            ?: throw UnsupportedImageException()
        CGImageDestinationAddImage(destination, this@toJpeg, properties)
        val isWritten = CGImageDestinationFinalize(destination)
        CFRelease(destination)
        if (!isWritten) throw UnsupportedImageException()
        CFDataGetBytePtr(output)?.readBytes(CFDataGetLength(output).toInt()) ?: throw UnsupportedImageException()
    } finally {
        CFRelease(properties)
        CFRelease(qualityNumber)
        CFRelease(type)
        CFRelease(output)
    }
}

@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun createMutableDictionary(): CFMutableDictionaryRef? =
    CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)

@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun CFDictionaryRef.getIntValue(key: CFTypeRef?): Int = memScoped {
    val number: CFNumberRef = CFDictionaryGetValue(this@getIntValue, key)?.reinterpret() ?: return 0
    val result = alloc<IntVar>()
    if (CFNumberGetValue(number, kCFNumberIntType, result.ptr)) result.value else 0
}

@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toCFData(): CFDataRef? = usePinned { pinned ->
    CFDataCreate(null, pinned.addressOf(0).reinterpret<UByteVar>(), size.convert())
}

@OptIn(ExperimentalForeignApi::class)
private fun CFRelease(pointer: CPointer<*>?) {
    pointer?.let { platform.CoreFoundation.CFRelease(it) }
}

/*
 * Why: CGFloat is a Float on the Apple Watch's arm64_32 and a Double on the other Apple targets, and appleMain compiles
 * for both, so the width is picked where the code is compiled for each.
 */
private inline fun <reified T> Double.toNativeWidth(): T = (if (T::class == Float::class) toFloat() else this) as T

private fun Double.toCGFloat(): CGFloat = toNativeWidth()

@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun createRect(
    width: Double,
    height: Double,
): CValue<CGRect> = CGRectMake(0.0.toCGFloat(), 0.0.toCGFloat(), width.toCGFloat(), height.toCGFloat())

@Suppress("ktlint:quare:named-arguments-required")
@OptIn(ExperimentalForeignApi::class)
private fun CGContextRef.fillWhite(
    width: Double,
    height: Double,
) {
    CGContextSetRGBFillColor(this, 1.0.toCGFloat(), 1.0.toCGFloat(), 1.0.toCGFloat(), 1.0.toCGFloat())
    CGContextFillRect(this, createRect(width, height))
}
