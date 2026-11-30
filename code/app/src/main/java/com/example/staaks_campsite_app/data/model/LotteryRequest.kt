package com.example.staaks_campsite_app.data.model

/**
 * An owner's request to include another owner's campsite in their lottery.
 *
 * Saved in the "lotteryRequests" collection under the id "lotteryId_campsiteId", so there is at
 * most one request per lottery and campsite. The request itself is sent to the other owner(s)
 * as a notification in their inbox.
 *
 * @property requestId the id of this request
 * @property lotteryId the lottery the campsite would be added to
 * @property campsiteId the campsite being requested
 * @property requesterId the owner of the lottery, who is asking
 * @property campsiteOwnerId the owner of the campsite, who can accept or deny
 * @property status "Pending" (waiting for the campsite owner), "Accepted", "Declined" (waiting
 * for the requester to decide what to do) or "Dropped" (the requester decided)
 * @property requestedAt when the request was sent, in milliseconds
 */
class LotteryRequest(
    var requestId: String = "",
    var lotteryId: String = "",
    var campsiteId: String = "",
    var requesterId: String = "",
    var campsiteOwnerId: String = "",
    var status: String = "Pending",
    var requestedAt: Long = 0L
)