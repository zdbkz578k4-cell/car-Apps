package app.darb.car.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The certificate most cars ask for, as a step of the setup. */
class CertificateStepTest {
    @Test fun `a new phone lacks it`() = assertEquals(false, certificateStep(google = false, trusted = emptySet()))

    @Test fun `done once it's there`() = assertEquals(true, certificateStep(google = true, trusted = setOf("Denso|Unit|1")))

    @Test fun `no step for a car that takes the phone without it`() = assertNull(certificateStep(google = false, trusted = setOf("Denso|Unit|1")))

    @Test fun `a program on a computer says nothing about cars`() = assertEquals(false, certificateStep(google = false, trusted = setOf("tcp")))
}
