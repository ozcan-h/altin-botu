package com.honeyday.app.data.db

import androidx.room.TypeConverter
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromLocalDate(d: LocalDate?): Long? = d?.toEpochDay()

    @TypeConverter
    fun toLocalDate(v: Long?): LocalDate? = v?.let { LocalDate.ofEpochDay(it) }
}

/** Yedekleme JSON'unda tarihler ISO-8601 metin olarak saklanır. */
object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
