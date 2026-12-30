package dev.kipmusic

import dev.kipmusic.data.Features
import org.junit.rules.ExternalResource

/** The look of a phone is switched off in the app. Its tests turn it on, so it still works when it comes back. */
class PhoneLook(private val on: Boolean = true) : ExternalResource() {
    override fun before() { Features.phoneLook = on }
    override fun after() { Features.phoneLook = false }
}
