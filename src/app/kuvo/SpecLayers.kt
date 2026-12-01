package app.kuvo

import app.absentmotion.model.Keyframe
import app.absentmotion.model.Layer
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import app.absentmotion.model.borders
import app.absentmotion.model.formatColor
import app.absentmotion.model.isKeyframed
import app.absentmotion.model.withBorderAdded
import app.absentmotion.model.withKeyframes

private fun element(name: String, keys: List<Key>?, fallback: String?): XmlNode? = when {
    keys != null && keys.isNotEmpty() -> XmlNode(name).withKeyframes(keys.map { Keyframe(it.t, it.v, it.e) })
    fallback != null -> XmlNode(name, mapOf("value" to fallback))
    else -> null
}

/** Turns a planned graphic into a real AbsentMotion layer. */
internal fun Spec.toLayer(scene: Scene, font: String, wrap: Int): Layer {
    val first = scene.frameAt(startMs)
    val last = maxOf(first, scene.frameAt(endMs - 1))
    val attrs = linkedMapOf(
        "id" to "${Layer.newId()}", "label" to label,
        "startTime" to "${scene.frameStart(first)}", "endTime" to "${scene.frameEnd(last)}",
        "fillType" to "color", "mediaFillMode" to "fill",
    )
    val transform = listOfNotNull(
        element("location", tracks["location"], MotionPlanner.v3(x, y)),
        element("scale", tracks["scale"], null),
        element("rotation", tracks["rotation"], null),
        element("opacity", tracks["opacity"], null),
    )
    val children = ArrayList<XmlNode>()
    children += XmlNode("transform", children = transform)
    children += XmlNode("fillColor", mapOf("value" to formatColor(color)))
    if (kind == "text") {
        attrs["size"] = MotionPlanner.f(textSize)
        attrs["font"] = this.font ?: font
        attrs["wrapWidth"] = "$wrap"
        attrs["align"] = "center"
        attrs["textMetrics"] = "pixel"
        children += XmlNode("content", text = text)
    } else {
        attrs["s"] = shape
        if (shape in setOf(".rect", ".roundrect", ".circle", ".plus"))
            children += XmlNode("property", linkedMapOf("name" to "size", "type" to "vec2", "value" to MotionPlanner.v2(w, h)))
        for ((name, value) in shapeProps) children += XmlNode("property", linkedMapOf("name" to name, "type" to (if (',' in value) "vec2" else "float"), "value" to value))
        if (shape == ".roundrect") children += XmlNode("property", linkedMapOf("name" to "cornerRadius", "type" to "float", "value" to MotionPlanner.f(cornerRadius)))
    }
    for (fx in effects) {
        val props = ArrayList<XmlNode>()
        for ((name, tv) in fx.values) if (name !in fx.keys) props += XmlNode("property", linkedMapOf("name" to name, "type" to tv.first, "value" to tv.second))
        for ((name, ks) in fx.keys) props += XmlNode("property", linkedMapOf("name" to name, "type" to "float", "value" to (ks.firstOrNull()?.v ?: "0.000000")))
            .withKeyframes(ks.map { Keyframe(it.t, it.v, it.e) })
        children += XmlNode("effect", linkedMapOf("id" to fx.id, "hidden" to "false"), props)
    }
    var layer = Layer(XmlNode(kind, attrs, children))
    if (outlineColor != null && outlineSize > 0) {
        layer = layer.withBorderAdded().let {
            val border = it.borders.last()
            it.withValue(border.colorRef, formatColor(outlineColor)).withValue(border.sizeRef, outlineSize.toString())
        }
    }
    return layer
}

/** Adds a beat pulse (scale keys) to the main clip, keeping its own scale as the base. */
internal fun Layer.withPulse(keys: List<Key>): Layer {
    if (keys.size < 3) return this
    val transform = node.child("transform") ?: XmlNode("transform")
    val old = transform.child("scale")
    if (old != null && old.isKeyframed) return this
    val base = old?.get("value")?.substringBefore(',')?.toFloatOrNull() ?: 1f
    val scaled = keys.map {
        val s = (it.v.substringBefore(',').toFloatOrNull() ?: 1f) * base
        Keyframe(it.t, MotionPlanner.v2(s, s), it.e)
    }
    return copy(node = node.withChild("transform", transform.withChild("scale", XmlNode("scale").withKeyframes(scaled))))
}
