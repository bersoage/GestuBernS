package app.gestuberns.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvdevTest {

    private val range = TouchRange(0, 1000, 0, 2000)
    private val ABS = EvdevParser.EV_ABS
    private val SYN = EvdevParser.EV_SYN

    @Test fun protocoloB_dosDedos() {
        val frames = ArrayList<Map<Int, Pt>>()
        val p = EvdevParser(range) { frames += it }
        // dedo 1 en ranura 0
        p.feed(ABS, EvdevParser.ABS_MT_TRACKING_ID, 41)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_X, 500)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_Y, 1000)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        // dedo 2 en ranura 1
        p.feed(ABS, EvdevParser.ABS_MT_SLOT, 1)
        p.feed(ABS, EvdevParser.ABS_MT_TRACKING_ID, 42)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_X, 250)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_Y, 500)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        // se mueve el dedo 1
        p.feed(ABS, EvdevParser.ABS_MT_SLOT, 0)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_X, 1000)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        // se levantan los dos
        p.feed(ABS, EvdevParser.ABS_MT_TRACKING_ID, -1)
        p.feed(ABS, EvdevParser.ABS_MT_SLOT, 1)
        p.feed(ABS, EvdevParser.ABS_MT_TRACKING_ID, -1)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)

        assertEquals(4, frames.size)
        assertEquals(mapOf(41 to Pt(0.5f, 0.5f)), frames[0])
        assertEquals(mapOf(41 to Pt(0.5f, 0.5f), 42 to Pt(0.25f, 0.25f)), frames[1])
        assertEquals(Pt(1f, 0.5f), frames[2][41])
        assertTrue(frames[3].isEmpty())
    }

    @Test fun protocoloA() {
        val frames = ArrayList<Map<Int, Pt>>()
        val p = EvdevParser(range) { frames += it }
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_X, 100)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_Y, 200)
        p.feed(SYN, EvdevParser.SYN_MT_REPORT, 0)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_X, 300)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_Y, 400)
        p.feed(SYN, EvdevParser.SYN_MT_REPORT, 0)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        p.feed(SYN, EvdevParser.SYN_MT_REPORT, 0)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        assertEquals(2, frames[0].size)
        assertEquals(Pt(0.3f, 0.2f), frames[0][1])
        assertTrue(frames[1].isEmpty())
    }

    @Test fun eventosPerdidosCierranElGesto() {
        val frames = ArrayList<Map<Int, Pt>>()
        val p = EvdevParser(range) { frames += it }
        p.feed(ABS, EvdevParser.ABS_MT_TRACKING_ID, 1)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_X, 10)
        p.feed(ABS, EvdevParser.ABS_MT_POSITION_Y, 10)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        p.feed(SYN, EvdevParser.SYN_DROPPED, 0)
        p.feed(SYN, EvdevParser.SYN_REPORT, 0)
        assertTrue(frames.last().isEmpty())
    }

    @Test fun detectaLaPantallaTactil() {
        val out = """
            add device 1: /dev/input/event5
              bus:      0000
              name:     "gpio-keys"
              events:
                KEY (0001): KEY_VOLUMEDOWN       KEY_VOLUMEUP
              input props:
                <none>
            add device 2: /dev/input/event3
              bus:      0000
              name:     "xiaomi-touch"
              events:
                KEY (0001): BTN_TOUCH
              input props:
                <none>
            add device 3: /dev/input/event2
              bus:      0000
              vendor    0000
              name:     "goodix_ts"
              events:
                KEY (0001): BTN_TOUCH            BTN_TOOL_FINGER
                ABS (0003): ABS_MT_SLOT           : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0
                            ABS_MT_TOUCH_MAJOR    : value 0, min 0, max 255, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_X     : value 0, min 0, max 14399, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_Y     : value 0, min 0, max 31999, fuzz 0, flat 0, resolution 0
                            ABS_MT_TRACKING_ID    : value 0, min 0, max 65535, fuzz 0, flat 0, resolution 0
              input props:
                INPUT_PROP_DIRECT
        """.trimIndent()
        val devs = DeviceProbe.parse(out)
        assertEquals(1, devs.size)
        val d = DeviceProbe.pick(devs)!!
        assertEquals("/dev/input/event2", d.path)
        assertEquals("goodix_ts", d.name)
        assertEquals(TouchRange(0, 14399, 0, 31999), d.range)
        assertTrue(d.direct)
    }
}
