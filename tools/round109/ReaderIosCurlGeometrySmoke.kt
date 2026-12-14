import io.legado.app.feature.reader.core.transition.ioscurl.control.CurlControl
import io.legado.app.feature.reader.core.transition.ioscurl.layout.CurlLayout
import io.legado.app.feature.reader.core.transition.ioscurl.mesh.CurlMesh
import io.legado.app.feature.reader.core.transition.ioscurl.mesh.CurlMeshInput
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlBinding
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlConfig
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlDirection
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlKind
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlPoint
import java.nio.ByteBuffer
import java.nio.ByteOrder

fun main() {
    val mesh = CurlMesh()
    var tested = 0
    for (direction in listOf(CurlDirection.Forward, CurlDirection.Reverse)) {
        for (binding in listOf(CurlBinding.Left, CurlBinding.Right, CurlBinding.Top, CurlBinding.Bottom)) {
            val config = CurlConfig(
                width = 360.0,
                height = 720.0,
                initial = CurlPoint(180.0, 360.0),
                binding = binding,
                direction = direction,
                kind = CurlKind.Manual,
            )
            val begin = CurlControl.begin(config)
            check(begin.durationSeconds > 0.0)
            val values = CurlControl.update(config, CurlPoint(140.0, 310.0)).renderValues()
            check(values.radius > 0.0 && values.time.isFinite() && values.angle.isFinite())
            val layout = CurlLayout.build(config)
            check(layout.passes.isNotEmpty())
            val frame = mesh.build(CurlMeshInput(values, config.width, config.height))
            check(frame.width > 0 && frame.height > 0 && frame.batches.isNotEmpty())
            for (batch in frame.batches) {
                check(batch.vertexCount > 0)
                check(batch.vertices.size == batch.vertexCount * 64)
                val bytes = ByteBuffer.wrap(batch.vertices).order(ByteOrder.LITTLE_ENDIAN)
                for (index in 0 until batch.vertexCount) {
                    for (offset in listOf(0, 4, 8, 12, 16, 20)) {
                        check(bytes.getFloat(index * 64 + offset).isFinite())
                    }
                }
            }
            tested++
        }
    }
    println("PASS iOS Curl control/layout/mesh smoke: $tested orientation-binding cases")
}
