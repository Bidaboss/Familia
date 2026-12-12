package fr.familia.app.core.photo

import com.google.firebase.storage.StorageException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotThereYetTest {
    @Test
    fun `a missing file of another family answers not allowed, and is sent all the same`() {
        assertTrue(notThereYet(StorageException.ERROR_OBJECT_NOT_FOUND))
        assertTrue(notThereYet(StorageException.ERROR_NOT_AUTHORIZED))
        assertFalse(notThereYet(StorageException.ERROR_RETRY_LIMIT_EXCEEDED))
        assertFalse(notThereYet(StorageException.ERROR_UNKNOWN))
    }
}
