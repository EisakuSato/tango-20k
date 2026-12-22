package com.tango.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressBackupTest {
    @Test fun roundTrip() {
        val records = listOf(LearnedRecord("the", 100L), LearnedRecord("naïve", 50L))
        val file = ProgressBackup.decode(ProgressBackup.encode(records, 200L))
        assertEquals(200L, file.exportedAt)
        assertEquals(records.toSet(), file.records.toSet())
    }

    @Test fun emptyList() {
        assertTrue(ProgressBackup.decode(ProgressBackup.encode(emptyList<LearnedRecord>(), 1L)).records.isEmpty())
    }

    @Test fun duplicatesKeepEarliestTime() {
        val text = """{"app":"tango","format":1,"exported_at":9,
            "learned":[{"lemma":"go","learned_at":5},{"lemma":"go","learned_at":3}]}"""
        assertEquals(listOf(LearnedRecord("go", 3L)), ProgressBackup.decode(text).records)
    }

    @Test fun missingTimeUsesExportTime() {
        val text = """{"app":"tango","format":1,"exported_at":9,"learned":[{"lemma":"go"}]}"""
        assertEquals(listOf(LearnedRecord("go", 9L)), ProgressBackup.decode(text).records)
    }

    @Test fun rejectsOtherFiles() {
        for (text in listOf(
            "not json",
            "[]",
            """{"app":"other","format":1,"learned":[]}""",
            """{"app":"tango","learned":[]}""",
            """{"app":"tango","format":1}""",
            """{"app":"tango","format":1,"learned":[{"lemma":""}]}""",
            """{"app":"tango","format":1,"learned":["go"]}""",
        )) {
            assertThrows(text, BackupFormatException::class.java) { ProgressBackup.decode(text) }
        }
    }

    @Test fun rejectsNewerFormat() {
        val e = assertThrows(BackupFormatException::class.java) {
            ProgressBackup.decode("""{"app":"tango","format":2,"learned":[]}""")
        }
        assertTrue(e.message!!.contains("新しい版"))
    }
}
