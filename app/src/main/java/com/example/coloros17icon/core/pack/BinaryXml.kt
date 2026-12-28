package com.example.coloros17icon.core.pack

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Mã hoá [Xml] sang định dạng XML nhị phân của Android để đặt trong res/xml của gói icon tạo trên máy. */
object BinaryXml {

    private const val NONE = -1

    fun encode(root: Xml): ByteArray {
        val strings = LinkedHashMap<String, Int>()
        fun id(s: String) = strings.getOrPut(s) { strings.size }
        fun collect(x: Xml) { id(x.name); x.attrs.forEach { id(it.first); id(it.second) }; x.children.forEach(::collect) }
        collect(root)

        val body = ByteArrayOutputStream()
        var line = 1
        fun emit(x: Xml) {
            line++
            val start = le(36 + x.attrs.size * 20)
            start.putShort(0x0102).putShort(16).putInt(36 + x.attrs.size * 20).putInt(line).putInt(NONE)
            start.putInt(NONE).putInt(id(x.name)).putShort(20).putShort(20).putShort(x.attrs.size.toShort())
                .putShort(0).putShort(0).putShort(0)
            x.attrs.forEach { (k, v) ->
                start.putInt(NONE).putInt(id(k)).putInt(id(v)).putShort(8).put(0).put(3).putInt(id(v))
            }
            body.write(start.array())
            x.children.forEach(::emit)
            body.write(le(24).putShort(0x0103).putShort(16).putInt(24).putInt(line).putInt(NONE).putInt(NONE).putInt(id(x.name)).array())
        }
        emit(root)

        val pool = stringPool(strings.keys.toList())
        val total = 8 + pool.size + body.size()
        return le(total).putShort(0x0003).putShort(8).putInt(total).put(pool).put(body.toByteArray()).array()
    }

    private fun stringPool(list: List<String>): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(list.size)
        list.forEachIndexed { i, s ->
            require(s.length < 0x8000)
            offsets[i] = data.size()
            val b = le(4 + s.length * 2).putShort(s.length.toShort())
            s.forEach { b.putChar(it) }
            data.write(b.putShort(0).array())
        }
        while (data.size() % 4 != 0) data.write(0)
        val header = 28
        val start = header + list.size * 4
        val out = le(start + data.size())
        out.putShort(0x0001).putShort(header.toShort()).putInt(start + data.size()).putInt(list.size).putInt(0).putInt(0).putInt(start).putInt(0)
        offsets.forEach { out.putInt(it) }
        return out.put(data.toByteArray()).array()
    }

    private fun le(size: Int) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
}
