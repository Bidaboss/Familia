package fr.familia.app.core.ui

import fr.familia.app.R
import fr.familia.app.core.theme.MemberColors
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Each member color has its name for TalkBack (audit design du 11/12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemberColorNameTest {

    @Test
    fun `every member color has a name, all different`() {
        val names = RuntimeEnvironment.getApplication().resources.getStringArray(R.array.member_color_names).toList()
        assertEquals(MemberColors.size, names.size)
        assertEquals(names.size, names.toSet().size)
    }
}
