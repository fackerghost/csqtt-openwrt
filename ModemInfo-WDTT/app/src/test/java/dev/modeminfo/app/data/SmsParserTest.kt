package dev.modeminfo.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsParserTest {
    @Test fun combinesMultipartMessagesAndKeepsTheirIndices() {
        val raw = """
            {"msg":[
              {"index":0,"sender":"RSCHS","timestamp":"07/16/26 15:39:20","reference":214,"part":1,"total":2,"content":"Сильный дождь. "},
              {"index":1,"sender":"RSCHS","timestamp":"07/16/26 15:39:20","reference":214,"part":2,"total":2,"content":"Тел. 112"},
              {"index":5,"sender":"YOTA","timestamp":"02/04/26 11:14:23","reference":152,"part":5,"total":5,"content":"Ваша Yota"}
            ]}
        """.trimIndent()

        val result = SmsParser.messages(raw)

        assertEquals(2, result.size)
        assertEquals(listOf(0, 1), result.first().indices)
        assertEquals("Сильный дождь. Тел. 112", result.first().content)
    }

    @Test fun parsesSimStorage() {
        val storage = SmsParser.storage("Storage type: SM, used: 9, total: 15")
        assertEquals("SM", storage.type)
        assertEquals(9, storage.used)
        assertEquals(15, storage.total)
    }

    @Test fun removesMmcliTextFromUssdReply() {
        val raw = "USSD session initiated; new reply from network: 'Ваш баланс: 59.13 руб.'"
        assertEquals("Ваш баланс: 59.13 руб.", SmsParser.ussdResponse(raw))
    }
}
