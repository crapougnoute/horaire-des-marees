package com.tidalwatch.core

import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
import java.time.Instant

fun utc(s: String): Instant = Instant.parse(s)
fun high(t: String, h: Double, coef: Int? = null) = TideEvent(utc(t), h, TideType.HIGH, coef)
fun low(t: String, h: Double) = TideEvent(utc(t), h, TideType.LOW)
