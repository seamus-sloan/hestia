package com.sloan.hestia.gear

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

class PictureTest : DescribeSpec({
    describe("switchPicture") {
        it("lets a refused switch pass once the projector shows the mode") {
            runTest {
                val shown = MutableStateFlow<String?>("Standard")
                launch {
                    delay(10.seconds)
                    shown.value = "FILMMAKER MODE"
                }

                switchPicture("FILMMAKER MODE", shown) { throw GearException("The projector rejected it with ERR4") }
            }
        }

        it("reports a refused switch the projector never makes") {
            runTest {
                val shown = MutableStateFlow<String?>("Standard")

                shouldThrow<GearException> {
                    switchPicture("FILMMAKER MODE", shown) { throw GearException("The projector rejected it with ERR4") }
                }.message shouldBe "The projector rejected it with ERR4"
            }
        }
    }
})
