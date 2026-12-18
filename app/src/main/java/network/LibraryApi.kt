package com.example.stismartlib.network

import com.example.stismartlib.network.dto.AcceptPriceBody
import com.example.stismartlib.network.dto.ApiEnvelope
import com.example.stismartlib.network.dto.AttendanceConfirmBody
import com.example.stismartlib.network.dto.AttendanceConfirmationDto
import com.example.stismartlib.network.dto.AttendancePassDto
import com.example.stismartlib.network.dto.PendingAttendanceConfirmationDto
import com.example.stismartlib.network.dto.TransactionsPageDto
import com.example.stismartlib.network.dto.BookCatalogItemDto
import com.example.stismartlib.network.dto.PublicTitleDto
import com.example.stismartlib.network.dto.BookCategoryDto
import com.example.stismartlib.network.dto.InLibraryUseDto
import com.example.stismartlib.network.dto.BorrowRequestReceiptDto
import com.example.stismartlib.network.dto.BorrowSubmitRequest
import com.example.stismartlib.network.dto.BorrowingHistoryDataDto
import com.example.stismartlib.network.dto.BorrowingScheduleDatesDto
import com.example.stismartlib.network.dto.BorrowingScheduleDto
import com.example.stismartlib.network.dto.CartStateDto
import com.example.stismartlib.network.dto.CatalogCopyDto
import com.example.stismartlib.network.dto.CreateBorrowingScheduleRequest
import com.example.stismartlib.network.dto.FineListDto
import com.example.stismartlib.network.dto.FineReceiptDto
import com.example.stismartlib.network.dto.ServiceChargeDto
import com.example.stismartlib.network.dto.LibraryScheduleDto
import com.example.stismartlib.network.dto.MyBooksDto
import com.example.stismartlib.network.dto.DeviceSwitchRequest
import com.example.stismartlib.network.dto.LoginData
import com.example.stismartlib.network.dto.LoginRequest
import com.example.stismartlib.network.dto.LoginResendData
import com.example.stismartlib.network.dto.LoginResendRequest
import com.example.stismartlib.network.dto.LoginVerifyRequest
import com.example.stismartlib.network.dto.MeUser
import com.example.stismartlib.network.dto.NotificationListDto
import com.example.stismartlib.network.dto.CancelBorrowRequestDto
import com.example.stismartlib.network.dto.RenewalDecisionDto
import com.example.stismartlib.network.dto.RenewalPreflightDto
import com.example.stismartlib.network.dto.RenewalRequestDto
import com.example.stismartlib.network.dto.ClearanceRecordDto
import com.example.stismartlib.network.dto.LostBookPolicyDto
import com.example.stismartlib.network.dto.RefreshRequest
import com.example.stismartlib.network.dto.ChangePasswordData
import com.example.stismartlib.network.dto.ChangePasswordRequest
import com.example.stismartlib.network.dto.ResetLinkData
import com.example.stismartlib.network.dto.ResetLinkRequest
import com.example.stismartlib.network.dto.PaymentCheckoutRequest
import com.example.stismartlib.network.dto.GcashOptionsDto
import com.example.stismartlib.network.dto.GcashReferenceCheckDto
import com.example.stismartlib.network.dto.GcashReferenceCheckRequest
import com.example.stismartlib.network.dto.GcashSubmissionDto
import com.example.stismartlib.network.dto.MockGcashCheckoutDto
import com.example.stismartlib.network.dto.MockGcashPayRequest
import com.example.stismartlib.network.dto.MockGcashSendResultDto
import com.example.stismartlib.network.dto.ReceiptDeliveryDto
import com.example.stismartlib.network.dto.PaymentDto
import com.example.stismartlib.network.dto.PaymentOptionsDto
import com.example.stismartlib.network.dto.PaymentQuoteRequest
import com.example.stismartlib.network.dto.PaymentSyncDto
import com.example.stismartlib.network.dto.RefundRequestBody
import com.example.stismartlib.network.dto.RefundRequestDto
import com.example.stismartlib.network.dto.RefundRequestOptionsDto
import com.example.stismartlib.network.dto.WithdrawRefundBody
import com.example.stismartlib.network.dto.PrintPricingDto
import com.example.stismartlib.network.dto.PrintQuoteDto
import com.example.stismartlib.network.dto.PrintReceiptDto
import com.example.stismartlib.network.dto.PrintRequestDto
import com.example.stismartlib.network.dto.PrintingRefundDto
import com.example.stismartlib.network.dto.PrintingRefundRequestBody
import com.example.stismartlib.network.dto.PrintServiceStatusDto
import com.example.stismartlib.network.dto.ProfileAvatarDto
import com.example.stismartlib.network.dto.ProfileMeDto
import com.example.stismartlib.network.dto.ProfileUpdateRequest
import com.example.stismartlib.network.dto.PushPhoneRegisterDto
import com.example.stismartlib.network.dto.PushPhoneRegisterRequest
import com.example.stismartlib.network.dto.PushPhoneStatusDto
import com.example.stismartlib.network.dto.RosterBeginRequest
import com.example.stismartlib.network.dto.RosterChallengeData
import com.example.stismartlib.network.dto.RosterCompleteData
import com.example.stismartlib.network.dto.RosterCompleteRequest
import com.example.stismartlib.network.dto.RosterGrantData
import com.example.stismartlib.network.dto.RosterStatusData
import com.example.stismartlib.network.dto.RosterVerifyRequest
import com.example.stismartlib.network.dto.ResearchCatalogItemDto
import com.example.stismartlib.network.dto.UserDashboardDto
import com.example.stismartlib.network.dto.ReservationItemDto
import com.example.stismartlib.network.dto.ReserveRequestDto
import com.example.stismartlib.network.dto.ReserveResultDto
import com.example.stismartlib.network.dto.SessionActivityData
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface LibraryApi {
    @POST("api/v1/auth/login")
    suspend fun login(
        @Body body: LoginRequest,
        @Header("Cookie") deviceCookie: String? = null,
    ): Response<ApiEnvelope<LoginData>>

    @POST("api/v1/auth/login/verify")
    suspend fun loginVerify(
        @Body body: LoginVerifyRequest,
        @Header("Cookie") deviceCookie: String? = null,
    ): Response<ApiEnvelope<LoginData>>

    @POST("api/v1/auth/login/resend")
    suspend fun loginResend(@Body body: LoginResendRequest): Response<ApiEnvelope<LoginResendData>>

    /** Keeps the server session alive (10-minute idle limit) and returns a renewed token. */
    @POST("api/v1/auth/activity")
    suspend fun sessionActivity(@Body body: Map<String, String> = emptyMap()): Response<ApiEnvelope<SessionActivityData>>

    /** Ends the other live session and signs in here; answers like `/auth/login/verify`, or 409 DEVICE_SWITCH_EXPIRED. */
    @Headers("x-library-device: 1")
    @POST("api/v1/auth/device/switch")
    suspend fun deviceSwitch(@Body body: DeviceSwitchRequest): Response<ApiEnvelope<LoginData>>

    /** Ends this session on the server when device sign-in is on; the server answers 404 DEVICE_DISABLED when it is off. */
    @Headers("x-library-device: 1")
    @POST("api/v1/auth/device/logout")
    suspend fun deviceLogout(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<Unit>

    /** Ends the session of a refresh token; works with an expired access token. The reply is never unwrapped. */
    @POST("api/v1/auth/refresh/revoke")
    suspend fun revokeRefresh(@Body body: RefreshRequest): Response<Unit>

    /** Emails a reset link to the account's saved school email; the same neutral reply whether or not an account matched. */
    @POST("api/v1/auth/password-recovery/link")
    suspend fun passwordRecoveryLink(@Body body: ResetLinkRequest): Response<ApiEnvelope<ResetLinkData>>

    /** Changes the signed-in account's password; the interceptor adds the stored bearer, and the server then revokes every session. */
    @POST("api/v1/auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<ApiEnvelope<ChangePasswordData>>

    /** Unified Student & Faculty account activation with automatic role detection (`main` Dec 9). */
    @GET("api/v1/auth/account-activation")
    suspend fun accountActivationStatus(): Response<ApiEnvelope<RosterStatusData>>

    @POST("api/v1/auth/account-activation/begin")
    suspend fun accountActivationBegin(@Body body: RosterBeginRequest): Response<ApiEnvelope<RosterChallengeData>>

    @POST("api/v1/auth/account-activation/verify")
    suspend fun accountActivationVerify(@Body body: RosterVerifyRequest): Response<ApiEnvelope<RosterGrantData>>

    @POST("api/v1/auth/account-activation/complete")
    suspend fun accountActivationComplete(@Body body: RosterCompleteRequest): Response<ApiEnvelope<RosterCompleteData>>

    /** Legacy Student-only roster activation kept as fallback for servers predating `/auth/account-activation`. */
    @GET("api/v1/auth/roster-registration")
    suspend fun rosterStatus(): Response<ApiEnvelope<RosterStatusData>>

    @POST("api/v1/auth/roster-registration/begin")
    suspend fun rosterBegin(@Body body: RosterBeginRequest): Response<ApiEnvelope<RosterChallengeData>>

    @POST("api/v1/auth/roster-registration/verify")
    suspend fun rosterVerify(@Body body: RosterVerifyRequest): Response<ApiEnvelope<RosterGrantData>>

    @POST("api/v1/auth/roster-registration/complete")
    suspend fun rosterComplete(@Body body: RosterCompleteRequest): Response<ApiEnvelope<RosterCompleteData>>

    @GET("api/v1/auth/me")
    suspend fun me(): Response<ApiEnvelope<MeUser>>

    @GET("api/v1/catalog/books")
    suspend fun books(
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("category_id") categoryId: Int? = null,
    ): Response<ApiEnvelope<List<BookCatalogItemDto>>>

    @GET("api/v1/catalog/categories")
    suspend fun bookCategories(): Response<ApiEnvelope<List<BookCategoryDto>>>

    @GET("api/v1/catalog/books/{titleId}")
    suspend fun bookOverview(@Path("titleId") titleId: Int): Response<ApiEnvelope<BookCatalogItemDto>>

    @GET("api/public/catalog/titles/{id}")
    suspend fun publicTitle(@Path("id") id: Int): Response<ApiEnvelope<PublicTitleDto>>

    @GET("api/v1/catalog/research/{id}")
    suspend fun researchOverview(@Path("id") id: Int): Response<ApiEnvelope<ResearchCatalogItemDto>>

    @GET("api/v1/borrowing/in-library")
    suspend fun inLibraryUses(): Response<ApiEnvelope<List<InLibraryUseDto>>>

    @POST("api/v1/reservations/request")
    suspend fun reserveBook(@Body body: ReserveRequestDto): Response<ApiEnvelope<ReserveResultDto>>

    @GET("api/v1/catalog/research")
    suspend fun research(
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): Response<ApiEnvelope<List<ResearchCatalogItemDto>>>

    @GET("api/v1/borrowing/history")
    suspend fun borrowingHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): Response<ApiEnvelope<BorrowingHistoryDataDto>>

    @POST("api/v1/borrow/submit-request")
    suspend fun submitBorrowRequest(@Body body: BorrowSubmitRequest): Response<ApiEnvelope<BorrowRequestReceiptDto>>

    @PUT("api/v1/circulation/requests/{transactionId}/cancel")
    suspend fun cancelBorrowRequest(
        @Path("transactionId") transactionId: Int,
        @Body body: CancelBorrowRequestDto = CancelBorrowRequestDto(),
    ): Response<ApiEnvelope<Any>>

    @GET("api/v1/borrowing/{transactionId}/renewals/preflight")
    suspend fun renewalPreflight(
        @Path("transactionId") transactionId: Int,
    ): Response<ApiEnvelope<RenewalPreflightDto>>

    @POST("api/v1/borrowing/{transactionId}/renewals")
    suspend fun requestRenewal(
        @Path("transactionId") transactionId: Int,
        @Body body: RenewalRequestDto,
    ): Response<ApiEnvelope<RenewalDecisionDto>>

    @GET("api/v1/reservations")
    suspend fun reservations(): Response<ApiEnvelope<List<ReservationItemDto>>>

    @PUT("api/v1/reservations/{reservationId}/cancel")
    suspend fun cancelReservation(@Path("reservationId") reservationId: Int): Response<ApiEnvelope<Any>>

    @GET("api/v1/borrowing-schedules/dates")
    suspend fun borrowingScheduleDates(): Response<ApiEnvelope<BorrowingScheduleDatesDto>>

    @GET("api/v1/borrowing-schedules")
    suspend fun borrowingSchedules(): Response<ApiEnvelope<List<BorrowingScheduleDto>>>

    @POST("api/v1/borrowing-schedules")
    suspend fun createBorrowingSchedule(
        @Body body: CreateBorrowingScheduleRequest,
    ): Response<ApiEnvelope<BorrowingScheduleDto>>

    @PUT("api/v1/borrowing-schedules/{scheduleId}/cancel")
    suspend fun cancelBorrowingSchedule(
        @Path("scheduleId") scheduleId: Int,
    ): Response<ApiEnvelope<BorrowingScheduleDto>>

    @GET("api/v1/fines/me")
    suspend fun fines(
        @Query("status") status: String = "all",
        @Query("period") period: String = "all",
        @Query("page") page: Int = 1,
        // Same page size as the web's StudentFinesPage.
        @Query("limit") limit: Int = 100,
    ): Response<ApiEnvelope<FineListDto>>

    @GET("api/v1/user/service-charges")
    suspend fun serviceCharges(@Query("page") page: Int = 1): Response<ApiEnvelope<List<ServiceChargeDto>>>

    @GET("api/v1/user/service-charges/receipts/{receiptId}/pdf")
    suspend fun serviceChargeReceiptPdf(@Path("receiptId") receiptId: Long): Response<ResponseBody>

    @GET("api/v1/user/payments/options")
    suspend fun paymentOptions(
        @Query("kind") kind: String,
        @Query("targetId") targetId: Int,
    ): Response<ApiEnvelope<PaymentOptionsDto>>

    @POST("api/v1/user/payments/quote")
    suspend fun quotePayment(
        @Body body: PaymentQuoteRequest,
    ): Response<ApiEnvelope<PaymentDto>>

    @POST("api/v1/user/payments/checkout")
    suspend fun checkoutPayment(
        @Body body: PaymentCheckoutRequest,
    ): Response<ApiEnvelope<PaymentDto>>

    /** Server page size defaults to 25 on `main` (12 on older servers), so no limit parameter is sent. */
    @GET("api/v1/user/payments/transactions")
    suspend fun paymentTransactions(
        @Query("channel") channel: String,
        @Query("search") search: String,
        @Query("page") page: Int,
        @Query("status") status: String? = null,
    ): Response<ApiEnvelope<TransactionsPageDto>>

    /** Served for Printing GCash payments only; reachable from the UI after the plan 16-04 production check. */
    @GET("api/v1/user/payments/{paymentId}/record/pdf")
    suspend fun paymentRecordPdf(@Path("paymentId") paymentId: String): Response<ResponseBody>

    /** Refund eligibility and the server quote; `amount` is sent only for a part refund. */
    @GET("api/v1/user/payments/{paymentId}/refund-options")
    suspend fun refundOptions(
        @Path("paymentId") paymentId: String,
        @Query("amount") amount: String? = null,
    ): Response<ApiEnvelope<RefundRequestOptionsDto>>

    @POST("api/v1/user/payments/{paymentId}/refund-requests")
    suspend fun createRefundRequest(
        @Path("paymentId") paymentId: String,
        @Body body: RefundRequestBody,
    ): Response<ApiEnvelope<RefundRequestDto>>

    @POST("api/v1/user/payments/refund-requests/{requestId}/withdraw")
    suspend fun withdrawRefundRequest(
        @Path("requestId") requestId: String,
        @Body body: WithdrawRefundBody,
    ): Response<ApiEnvelope<RefundRequestDto>>

    @POST("api/v1/user/payments/sync")
    suspend fun syncPayments(
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<PaymentSyncDto>>

    @GET("api/v1/user/payments/{paymentId}")
    suspend fun readPayment(
        @Path("paymentId") paymentId: String,
    ): Response<ApiEnvelope<PaymentDto>>

    @POST("api/v1/user/payments/{paymentId}/check")
    suspend fun checkPayment(
        @Path("paymentId") paymentId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<PaymentDto>>

    @POST("api/v1/user/payments/{paymentId}/resume")
    suspend fun resumePayment(
        @Path("paymentId") paymentId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<PaymentDto>>

    @POST("api/v1/user/payments/{paymentId}/cancel")
    suspend fun cancelPayment(
        @Path("paymentId") paymentId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<PaymentDto>>

    @GET("api/v1/user/payments/gcash-options")
    suspend fun gcashOptions(
        @Query("kind") kind: String,
        @Query("targetId") targetId: Int,
    ): Response<ApiEnvelope<GcashOptionsDto>>

    @GET("api/v1/user/payments/gcash-qr")
    suspend fun gcashQrImage(): Response<ResponseBody>

    @POST("api/v1/user/payments/gcash-reference-check")
    suspend fun checkGcashReference(
        @Body body: GcashReferenceCheckRequest,
    ): Response<ApiEnvelope<GcashReferenceCheckDto>>

    @Multipart
    @POST("api/v1/user/payments/gcash-submissions")
    suspend fun submitGcashReceipt(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part receipt: MultipartBody.Part,
    ): Response<ApiEnvelope<GcashSubmissionDto>>

    @GET("api/v1/user/payments/gcash-submissions/{submissionId}")
    suspend fun readGcashSubmission(
        @Path("submissionId") submissionId: String,
    ): Response<ApiEnvelope<GcashSubmissionDto>>

    @GET("api/v1/user/payments/gcash-submissions/{submissionId}/receipt-image")
    suspend fun gcashSubmissionReceiptImage(
        @Path("submissionId") submissionId: String,
    ): Response<ResponseBody>

    @POST("api/v1/user/payments/gcash-submissions/{submissionId}/cancel")
    suspend fun cancelGcashSubmission(
        @Path("submissionId") submissionId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<GcashSubmissionDto>>

    @POST("api/v1/user/payments/mock-gcash/pay")
    suspend fun mockGcashPay(
        @Body body: MockGcashPayRequest,
    ): Response<ApiEnvelope<MockGcashCheckoutDto>>

    @POST("api/v1/user/payments/mock-gcash/{checkoutId}/send-to-admin")
    suspend fun sendMockGcashToAdmin(
        @Path("checkoutId") checkoutId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<MockGcashSendResultDto>>

    @GET("api/v1/user/payments/mock-gcash/{checkoutId}/receipt-image")
    suspend fun mockGcashReceiptImage(
        @Path("checkoutId") checkoutId: String,
        @Query("download") download: Int? = null,
    ): Response<ResponseBody>

    @GET("api/v1/user/payments/receipt-deliveries")
    suspend fun receiptDeliveries(): Response<ApiEnvelope<List<ReceiptDeliveryDto>>>

    @GET("api/v1/user/payments/receipt-deliveries/{deliveryId}/proof-image")
    suspend fun receiptDeliveryProofImage(
        @Path("deliveryId") deliveryId: String,
    ): Response<ResponseBody>

    @GET("api/v1/profile/me")
    suspend fun profileMe(): Response<ApiEnvelope<ProfileMeDto>>

    @PATCH("api/v1/profile/me")
    suspend fun updateProfileMe(@Body body: ProfileUpdateRequest): Response<ApiEnvelope<ProfileMeDto>>

    @GET("api/v1/profile/avatar/me")
    suspend fun profileAvatarMe(): Response<ApiEnvelope<ProfileAvatarDto>>

    @Multipart
    @POST("api/v1/profile/avatar/me")
    suspend fun uploadProfileAvatarMe(
        @Part image: MultipartBody.Part,
    ): Response<ApiEnvelope<ProfileAvatarDto>>

    @GET("api/v1/notifications")
    suspend fun notifications(@Query("limit") limit: Int = 100): Response<ApiEnvelope<NotificationListDto>>

    @PATCH("api/v1/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Int): Response<ApiEnvelope<Any>>

    @PATCH("api/v1/notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<ApiEnvelope<Any>>

    @DELETE("api/v1/notifications/{id}")
    suspend fun deleteNotification(@Path("id") id: Int): Response<ApiEnvelope<Any>>

    @DELETE("api/v1/notifications")
    suspend fun deleteAllNotifications(): Response<ApiEnvelope<Any>>

    /** 200 {available:true} when the server can push to phones; any other answer means hide the push UI. */
    @GET("api/v1/notifications/push/phone")
    suspend fun pushPhoneStatus(): Response<ApiEnvelope<PushPhoneStatusDto>>

    /** Registers this phone for push; the server keeps one phone per account. */
    @PUT("api/v1/notifications/push/phone")
    suspend fun registerPushPhone(@Body body: PushPhoneRegisterRequest): Response<ApiEnvelope<PushPhoneRegisterDto>>

    @DELETE("api/v1/notifications/push/phone")
    suspend fun unregisterPushPhone(): Response<ApiEnvelope<PushPhoneRegisterDto>>

    /** Sign-out only: removes this phone with the signed-out session's own bearer, so it never refreshes. The reply is never unwrapped. */
    @DELETE("api/v1/notifications/push/phone")
    suspend fun signOutPushPhone(@Header("Authorization") bearer: String): Response<Unit>

    @GET("api/v1/printing/service-status")
    suspend fun printServiceStatus(): Response<ApiEnvelope<PrintServiceStatusDto>>

    @GET("api/v1/printing/requests")
    suspend fun printRequests(): Response<ApiEnvelope<List<PrintRequestDto>>>

    @GET("api/v1/printing/receipts")
    suspend fun printReceipts(): Response<ApiEnvelope<List<PrintReceiptDto>>>

    @GET("api/v1/printing/receipts/{receiptId}")
    suspend fun printReceipt(
        @Path("receiptId") receiptId: Int,
    ): Response<ApiEnvelope<PrintReceiptDto>>

    @GET("api/v1/catalog/copies/{barcode}")
    suspend fun catalogCopy(@Path("barcode") barcode: String): Response<ApiEnvelope<CatalogCopyDto>>

    @GET("api/v1/dashboard")
    suspend fun userDashboard(): Response<ApiEnvelope<UserDashboardDto>>

    @GET("api/v1/borrow/cart-state")
    suspend fun cartState(): Response<ApiEnvelope<CartStateDto>>

    @GET("api/v1/borrowing/my-books")
    suspend fun myBooks(): Response<ApiEnvelope<MyBooksDto>>

    @GET("api/v1/notifications/schedule")
    suspend fun librarySchedule(): Response<ApiEnvelope<LibraryScheduleDto>>

    @GET("api/v1/fines/receipts")
    suspend fun fineReceipts(): Response<ApiEnvelope<List<FineReceiptDto>>>

    @GET("api/v1/fines/receipts/{receiptId}.pdf")
    suspend fun fineReceiptPdf(@Path("receiptId") receiptId: Long): Response<ResponseBody>

    @GET("api/v1/printing/receipts/{receiptId}/pdf")
    suspend fun printReceiptPdf(
        @Path("receiptId") receiptId: Int,
    ): Response<ResponseBody>

    @GET("api/v1/printing/requests/{requestId}/invoice/pdf")
    suspend fun printInvoicePdf(
        @Path("requestId") requestId: Int,
    ): Response<ResponseBody>

    @GET("api/v1/printing/pricing")
    suspend fun printPricing(): Response<ApiEnvelope<List<PrintPricingDto>>>

    /** Send either [document] or the [analysisId] of an earlier quote of the same file and paper. */
    @Multipart
    @POST("api/v1/printing/quote")
    suspend fun quotePrint(
        @Part document: MultipartBody.Part?,
        @Part("analysis_id") analysisId: RequestBody?,
        @Part("service_kind") serviceKind: RequestBody,
        @Part("number_of_copies") numberOfCopies: RequestBody,
        @Part("print_type") printType: RequestBody,
        @Part("paper_size") paperSize: RequestBody,
        @Part("page_count") pageCount: RequestBody,
    ): Response<ApiEnvelope<PrintQuoteDto>>

    /** The server prints from the quoted analysis, so the file is not sent again. */
    @Multipart
    @POST("api/v1/printing/requests")
    suspend fun submitPrintRequest(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
    ): Response<ApiEnvelope<PrintRequestDto>>

    @PUT("api/v1/printing/requests/{requestId}/cancel")
    suspend fun cancelPrintRequest(
        @Path("requestId") requestId: Int,
    ): Response<ApiEnvelope<Any>>

    @POST("api/v1/printing/requests/{requestId}/accept-price")
    suspend fun acceptPrintPrice(
        @Path("requestId") requestId: Int,
        @Body body: AcceptPriceBody,
    ): Response<ApiEnvelope<Any>>

    @POST("api/v1/printing/requests/{requestId}/refund-request")
    suspend fun requestPrintingRefund(
        @Path("requestId") requestId: Int,
        @Body body: PrintingRefundRequestBody,
    ): Response<ApiEnvelope<PrintingRefundDto>>

    @POST("api/v1/printing/refunds/{refundId}/cancel")
    suspend fun cancelPrintingRefund(
        @Path("refundId") refundId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<PrintingRefundDto>>

    @GET("api/v1/printing/refunds/{refundId}/pdf")
    suspend fun printingRefundPdf(
        @Path("refundId") refundId: String,
        @Query("download") download: Int? = null,
    ): Response<ResponseBody>

    @GET("api/v1/printing/refunds/{refundId}/proof-image")
    suspend fun printingRefundProofImage(
        @Path("refundId") refundId: String,
        @Query("download") download: Int? = null,
    ): Response<ResponseBody>

    @GET("api/v1/clearance/me")
    suspend fun clearanceMe(): Response<ApiEnvelope<ClearanceRecordDto>>

    @GET("api/v1/clearance/lost-book-policy")
    suspend fun lostBookPolicy(): Response<ApiEnvelope<LostBookPolicyDto>>

    @POST("api/v1/clearance/lost-books/{transactionId}/report")
    suspend fun reportLostBook(
        @Path("transactionId") transactionId: Int,
    ): Response<ApiEnvelope<Any>>

    @GET("api/v1/attendance/pass")
    suspend fun attendancePass(): Response<ApiEnvelope<AttendancePassDto>>

    @GET("api/v1/attendance/pass.png")
    suspend fun attendancePassPng(): Response<ResponseBody>

    @GET("api/v1/attendance/confirmations/pending")
    suspend fun pendingAttendanceConfirmation(): Response<ApiEnvelope<PendingAttendanceConfirmationDto>>

    @POST("api/v1/attendance/confirmations/{confirmationId}/confirm")
    suspend fun confirmAttendance(
        @Path("confirmationId") confirmationId: String,
        @Body body: AttendanceConfirmBody,
    ): Response<ApiEnvelope<AttendanceConfirmationDto>>

    @POST("api/v1/attendance/confirmations/{confirmationId}/cancel")
    suspend fun cancelAttendanceConfirmation(
        @Path("confirmationId") confirmationId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<AttendanceConfirmationDto>>
}
