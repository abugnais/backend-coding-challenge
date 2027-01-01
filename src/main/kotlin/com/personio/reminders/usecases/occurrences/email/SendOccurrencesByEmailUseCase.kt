package com.personio.reminders.usecases.occurrences.email

import com.personio.reminders.domain.occurrences.OccurrencesRepository
import com.personio.reminders.infra.mail.MailerService
import com.personio.reminders.infra.mail.Message
import java.time.Instant
import java.time.ZoneId
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service

/**
 * This class is a use case responsible for notifying employees by email about their reminder's occurrences.
 */
@Service
class SendOccurrencesByEmailUseCase(
    /**
     * The following properties are injected by Spring's Dependency Injection container,
     * during the instantiation of this controller.
     */
    private val occurrences: OccurrencesRepository,
    private val mailer: MailerService
) {

    /**
     * This method is invoked every 5 minutes by the Spring Framework.
     * Scheduling is enabled by `@EnableScheduling` annotation in `Application.kt`
     *
     * Occurrences are evaluated against each employee's local timezone (stored on the
     * reminder) so that a reminder set for 17:30 in America/New_York fires at 17:30
     * local time, not 17:30 UTC.
     */
    @Scheduled(cron = "0 */5 * * * *")
    fun sendReminders() {
        val nowUtc = Instant.now()
        occurrences.findAllUnacknowledged()
            .filter { !it.isNotificationSent }
            .forEach { occurrence ->
                val reminder = occurrence.reminder
                val employeeNow = nowUtc.atZone(ZoneId.of(reminder.timezone)).toInstant()
                if (Instant.parse(reminder.date).isBefore(employeeNow)) {
                    val message = Message(reminder.text, reminder.employeeId)
                    try {
                        mailer.send(message)
                    } finally {
                        occurrences.markAsNotified(occurrence)
                    }
                }
            }
    }
}
