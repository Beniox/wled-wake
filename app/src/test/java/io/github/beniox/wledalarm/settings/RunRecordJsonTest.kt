package io.github.beniox.wledalarm.settings

import io.github.beniox.wledalarm.wled.WledFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunRecordJsonTest {
    @Test fun keepsStatusLightsAndDetail() {
        val record = RunRecord(
            atMillis = 1_700_000_000_000,
            status = RunStatus.SENT,
            lights = listOf(LightOutcome("10.0.0.5", null), LightOutcome("wled.local", WledFailure.TIMEOUT)),
            detail = "interactive=false idle=true"
        )

        assertEquals(record, RunRecordJson.read(RunRecordJson.write(record)))
    }

    @Test fun ignoresMissingRecord() {
        assertNull(RunRecordJson.read(null))
    }

    @Test fun ignoresDamagedOrUnknownRecord() {
        assertNull(RunRecordJson.read("not json"))
        assertNull(RunRecordJson.read("""{"at":1,"status":"FUTURE_STATUS","lights":[]}"""))
    }
}
