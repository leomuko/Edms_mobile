package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.communications.Addressee
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.parseBody
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal object SeedLetters {
    const val ACK_LETTER = "letter-rent-review"
    const val OUT_LETTER = "letter-renewal"

    private val northwind = Addressee("The Operations Manager", null, "Northwind Holdings", listOf("14 Harbour Street", "Riverton"))

    private fun ext(name: String, title: String?, org: String, vararg lines: String) = Addressee(name, title, org, lines.toList())

    fun northwind(now: Instant, r: Roster, pool: AttachmentPool): List<Letter> {
        var n = 100
        fun letter(
            id: String,
            subject: String,
            text: String,
            direction: LetterDirection,
            other: Addressee,
            ago: Duration,
            ack: Boolean = false,
            read: Boolean = true,
            acknowledged: Boolean = false,
            expiresIn: Duration? = null,
            attachments: List<Attachment> = emptyList(),
            pdf: String? = null,
        ): Letter {
            val ref = (if (direction == LetterDirection.IN_TRAY) "NWH/IN/2026/" else "NWH/OUT/2026/") + (++n)
            val sent = now - ago
            return Letter(
                LetterId(id), ref, subject, parseBody(text), text.substringBefore('\n').take(120), direction,
                from = if (direction == LetterDirection.IN_TRAY) other else northwind, to = if (direction == LetterDirection.IN_TRAY) northwind else other,
                registeredBy = r["Elena"], sentAt = sent, expiresAt = expiresIn?.let { now + it }, requiresAcknowledgement = ack,
                readAt = if (direction == LetterDirection.IN_TRAY && read) sent + 3.hours else null,
                acknowledgedAt = if (acknowledged) sent + 5.hours else null, attachments = attachments,
                pdfFileId = pdf?.let { FileId(it) } ?: pool.add("${ref.replace('/', '-')}.pdf", 96_000).fileId,
            )
        }
        val estates = ext("Mrs. Joyce Adeyemi", "Estates Manager", "Harbour Estates Ltd", "2 Dock Lane", "Riverton")
        val cedar = ext("Mr. Felix Armitage", "Account Director", "Cedar Mutual Insurance", "88 High Street", "Riverton")
        val auditors = ext("Ms. Beatrice Marlow", "Partner", "Marlow & Dube Auditors", "5 Ledger Court", "Riverton")
        val bluewater = ext("Mr. Tendai Marlow", "Director", "Bluewater Facilities Ltd", "7 Quay Road", "Riverton")
        return listOf(
            letter(ACK_LETTER, "Notice of rent review: Riverton premises", "We write to notify you that the rent for the Riverton premises will be reviewed with effect from 1 March 2027.\n\nPlease acknowledge receipt of this notice. A valuation report is attached.", LetterDirection.IN_TRAY, estates, 1.days, ack = true, read = false, expiresIn = 20.days, attachments = listOf(pool.add("Valuation Report.pdf", 880_000))),
            letter("letter-tax", "Tax compliance certificate for 2026", "Please find enclosed the tax compliance certificate for the year ended 30 June 2026. It is valid for twelve months.", LetterDirection.IN_TRAY, ext("The Commissioner", null, "Riverton Revenue Authority", "1 Treasury Square", "Riverton"), 12.days, attachments = listOf(pool.add("Tax Compliance Certificate.pdf", 190_000))),
            letter("letter-insurance", "Insurance renewal quotation", "Our quotation for the renewal of your property and liability cover is enclosed. It remains open for thirty days.", LetterDirection.IN_TRAY, cedar, 2.days, read = false, expiresIn = 28.days, attachments = listOf(pool.add("Renewal Quotation.pdf", 410_000))),
            letter("letter-tender", "Request for tender clarification", "Bluewater Facilities would like clarification on sections 4 and 6 of the cleaning services tender. Please confirm receipt and reply within five working days.", LetterDirection.IN_TRAY, bluewater, 6.days, ack = true, expiresIn = 2.days),
            letter("letter-audit", "Audit engagement letter for the year ending 31 December 2026", "We are pleased to confirm our engagement as your auditors. Please sign and return the enclosed copy.\n\nWe ask you to acknowledge this letter by the end of this week.", LetterDirection.IN_TRAY, auditors, 5.hours, ack = true, read = false, expiresIn = 3.days, attachments = listOf(pool.add("Engagement Terms.pdf", 520_000))),
            letter("letter-forum", "Invitation: Regional Logistics Forum", "You are invited to the Regional Logistics Forum in Nairobi on 12 February. Registration is free for members.", LetterDirection.IN_TRAY, ext("Ms. Wanjiku Karimi", "Secretary", "Regional Logistics Forum", "Conference House", "Nairobi"), 15.days),
            letter(OUT_LETTER, "Renewal of the facilities services agreement", "Thank you for the service your team has given our offices over the past two years. We would like to renew the agreement for a further twelve months.\n\nPlease confirm in writing that you accept these terms.", LetterDirection.OUT_TRAY, bluewater, 5.days, pdf = SeedDocuments.LETTER_FILE, attachments = listOf(Attachment(FileId(SeedDocuments.LETTER_FILE), "Bluewater Renewal Letter.pdf", FileKind.PDF, 2_407))),
            letter("letter-reply", "Response to tender clarification", "Please find our answers to your questions on sections 4 and 6 of the tender.", LetterDirection.OUT_TRAY, bluewater, 3.days),
            letter("letter-intent", "Notice of intent: warehouse lease", "We give notice of our intention to take a lease on the Harbour warehouse, subject to contract.", LetterDirection.OUT_TRAY, estates, 21.days),
        )
    }

    fun circulars(now: Instant, r: Roster, pool: AttachmentPool): List<Circular> {
        var n = 0
        fun c(id: String, subject: String, text: String, from: Person, ago: Duration, ack: Boolean = false, read: Boolean = false, acknowledged: Boolean = false, expiresIn: Duration? = null, attachments: List<Attachment> = emptyList()): Circular {
            val sent = now - ago
            return Circular(
                CircularId(id), "NWH/CIR/2026/${++n + 20}", subject, parseBody(text), text.substringBefore('\n').take(120), from, sent, expiresIn?.let { now + it }, ack,
                if (read) sent + 2.hours else null, if (acknowledged) sent + 3.hours else null, attachments,
            )
        }
        return listOf(
            c("circ-holiday", "Public holiday arrangements", "Offices close on 25 and 26 December and on 1 January. Essential services follow the on-call rota.", r["Samuel"], 3.hours),
            c("circ-security", "Reminder: lock your screen and report phishing", "Report suspicious e-mails with the Report button. Never share your sign-in code.", r["Joseph"], 1.days, ack = true, expiresIn = 10.days),
            c("circ-parking", "North car park resurfacing", "The north car park is closed from Monday for three days. Please use the south car park.", r["Elena"], 2.days),
            c("circ-ethics", "Annual declaration of interests", "Every manager must submit the annual declaration of interests by 15 January.", r["Aisha"], 3.days, ack = true, read = true, expiresIn = 21.days, attachments = listOf(pool.add("Declaration Form.docx", 36_000))),
            c("circ-wellbeing", "Wellbeing week programme", "Join the wellbeing week from 9 to 13 February. The full programme is attached.", r["Mariam"], 5.days, read = true, attachments = listOf(pool.add("Wellbeing Week Programme.pdf", 260_000))),
            c("circ-finance", "New expense claim portal", "Expense claims move to the new portal in January. A short guide is attached; please acknowledge.", r["Hassan"], 6.days, ack = true, read = true, acknowledged = true),
            c("circ-welcome", "Message from the Chief Operating Officer", "Thank you for a strong year. Details of the January all-hands follow shortly.", r["Tomas"], 9.days, read = true),
        )
    }

    fun lakeside(now: Instant, r: Roster): List<Circular> = listOf(
        Circular(CircularId("lk-circ-1"), "LKF/CIR/2026/3", "Year-end volunteer thanks", parseBody("Thank you to all volunteers for a busy year."), "Thank you to all volunteers for a busy year.", r["Rosa"], now - 2.days, null, false, null, null, emptyList()),
    )
}
