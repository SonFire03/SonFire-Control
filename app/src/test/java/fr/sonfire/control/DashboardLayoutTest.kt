package fr.sonfire.control
import org.junit.Assert.assertEquals
import org.junit.Test
class DashboardLayoutTest {
    @Test fun landscapeReservesRailAndReducesColumnsForLargeText() {
        assertEquals(4,dashboardColumns(850,390,1f))
        assertEquals(2,dashboardColumns(850,390,1.5f))
        assertEquals(1,dashboardColumns(640,360,1.8f))
    }
    @Test fun portraitRetainsPreviousDensityRules() {
        assertEquals(2,dashboardColumns(390,850,1f))
        assertEquals(1,dashboardColumns(390,850,1.5f))
        assertEquals(4,dashboardColumns(800,1200,1f))
    }
}
