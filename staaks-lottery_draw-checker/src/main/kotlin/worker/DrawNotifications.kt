package worker

import com.example.staaks_campsite_app.data.NOT_SELECTED_TITLE
import com.example.staaks_campsite_app.data.WIN_TITLE
import com.example.staaks_campsite_app.data.model.NotificationType
import com.example.staaks_campsite_app.data.model.SYSTEM_SENDER
import com.example.staaks_campsite_app.data.model.WaitlistEntry
import com.example.staaks_campsite_app.data.notSelectedMessage
import com.example.staaks_campsite_app.data.winMessage
import com.google.cloud.Timestamp
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.Transaction
import java.util.concurrent.TimeUnit

// one notification the worker will save, before it is turned into a firestore document
data class DrawNotice(
    val recipientId: String,
    val type: String,
    val title: String,
    val message: String
)

/*
 * sends the win and not-selected notifications for a draw (US 01.03.01, US 01.03.02)
 *
 * the notifications are added to the draw's own transaction, so they are only saved
 * if the draw is saved. if firestore retries the transaction, the earlier attempt's
 * writes are thrown away, so nobody gets the same notification twice.
 *
 * the document fields match the app's Notification model, so the inbox and the
 * admin log show these like any other notification
 */
class DrawNotifications {

    // works out who to notify from the plan the planner made
    fun notices(
        plan: DrawPlan,
        entries: List<WaitlistEntry>,
        isFirstDraw: Boolean,
        campsiteName: String
    ): List<DrawNotice> {
        // entries the plan marks as Selected are the new winners
        val selectedEntryIds = mutableSetOf<String>()
        for (entryChange in plan.entryChanges) {
            val selected = entryChange.changes.any {
                it.fieldName == "status" && it.newValue == "Selected"
            }
            if (selected) {
                selectedEntryIds.add(entryChange.entryId)
            }
        }

        val winnerIds = entries
            .filter { it.entryId in selectedEntryIds }
            .map { it.entrantId }
            .filter { it.isNotBlank() }
            .toSet()

        val notices = mutableListOf<DrawNotice>()
        for (winnerId in winnerIds.sorted()) {
            notices.add(
                DrawNotice(
                    recipientId = winnerId,
                    type = NotificationType.WIN,
                    title = WIN_TITLE,
                    message = winMessage(campsiteName)
                )
            )
        }

        // only the first draw tells the others they were not selected.
        // a redraw only notifies the new winner, as US 01.03.02 says
        if (isFirstDraw) {
            val eligible = plan.lotteryChanges
                .firstOrNull { it.fieldName == "eligibleEntrantIds" }
                ?.newValue as? List<*> ?: emptyList<Any>()

            val notSelectedIds = eligible
                .filterIsInstance<String>()
                .filter { it.isNotBlank() && it !in winnerIds }
                .toSortedSet()

            for (entrantId in notSelectedIds) {
                notices.add(
                    DrawNotice(
                        recipientId = entrantId,
                        type = NotificationType.NOT_SELECTED,
                        title = NOT_SELECTED_TITLE,
                        message = notSelectedMessage(campsiteName)
                    )
                )
            }
        }

        return notices
    }

    // adds one notification document per notice to the transaction
    fun addToTransaction(
        transaction: Transaction,
        notificationsRef: CollectionReference,
        notices: List<DrawNotice>,
        lotteryId: String,
        campsiteId: String,
        campsiteName: String,
        now: Long
    ): Int {
        if (notices.isEmpty()) return 0

        // every notification from one draw shares a batchId, like the app's sends
        val batchId = notificationsRef.document().id
        val sentAt = Timestamp.ofTimeMicroseconds(TimeUnit.MILLISECONDS.toMicros(now))

        for (notice in notices) {
            val reference = notificationsRef.document()
            transaction.set(
                reference,
                mapOf(
                    "notificationId" to reference.id,
                    "senderId" to SYSTEM_SENDER,
                    "recipientId" to notice.recipientId,
                    "campsiteId" to campsiteId,
                    "campsiteName" to campsiteName,
                    "type" to notice.type,
                    "title" to notice.title,
                    "message" to notice.message,
                    "lotteryId" to lotteryId,
                    "reservationId" to "",
                    "batchId" to batchId,
                    "sentAt" to sentAt,
                    "isRead" to false,
                    "cleared" to false
                )
            )
        }

        return notices.size
    }
}
