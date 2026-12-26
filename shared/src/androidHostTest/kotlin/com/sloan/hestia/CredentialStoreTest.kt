package com.sloan.hestia

import com.sloan.hestia.gear.Room
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class CredentialStoreTest : DescribeSpec({
    fun storeHolding(saved: String?): CredentialStore {
        var file = saved
        return CredentialStore(read = { file }, write = { file = it })
    }

    describe("CredentialStore") {
        it("holds nothing on a new device") {
            storeHolding(null).load() shouldBe Credentials()
        }

        it("returns what was saved") {
            val credentials = Credentials(homeAssistantToken = "ha", jellyfinToken = "jf", seerrCookie = "connect.sid=1")
            val store = storeHolding(null)

            store.save(credentials)

            store.load() shouldBe credentials
        }

        it("reads credentials that hold fields it doesn't know") {
            storeHolding("""{"homeAssistantToken":"ha","homeAssistantUrl":"http://ha"}""").load() shouldBe
                Credentials(homeAssistantToken = "ha")
        }

        it("remembers the room") {
            val store = storeHolding(null)

            store.save(Credentials(room = Room.Office))

            store.load().room shouldBe Room.Office
        }

        it("falls back to the theater from a room that is gone") {
            storeHolding("""{"homeAssistantToken":"ha","room":"Attic"}""").load() shouldBe
                Credentials(homeAssistantToken = "ha", room = Room.Theater)
        }
    }
})
