import java.nio.ByteBuffer

data class CustomShaderOutputs(
    val feedbackPng: ByteBuffer,
    val backdropPng: ByteBuffer,
    val movie: ByteBuffer?,
)
