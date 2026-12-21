package com.crossborder.procurement.android.data;

import com.crossborder.procurement.android.model.Models;

import java.util.List;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ApiService {

    @POST("api/auth/login")
    Call<Models.LoginResponse> login(@Body Models.LoginRequest request);

    @POST("api/auth/register")
    Call<Models.LoginResponse> register(@Body Models.RegisterRequest request);

    @GET("api/auth/me")
    Call<LoginEnvelope> me();

    @PUT("api/auth/me")
    Call<LoginEnvelope> updateProfile(@Body Models.ProfileUpdate request);

    @POST("api/auth/logout")
    Call<Void> logout();

    @GET("api/customer/demands")
    Call<Models.Page<Models.DemandSummary>> demands(@Query("status") String status,
                                                    @Query("page") int page,
                                                    @Query("size") int size);

    @POST("api/customer/demands")
    Call<Models.DemandDetail> createDemand(@Header("Idempotency-Key") String key,
                                           @Body Models.DemandCreate request);

    @GET("api/customer/demands/{id}")
    Call<Models.DemandDetail> demand(@Path("id") long id);

    @PUT("api/customer/demands/{id}")
    Call<Models.DemandDetail> updateDemand(@Path("id") long id,
                                           @Body Models.DemandUpdate request);

    @POST("api/customer/demands/{id}/messages")
    Call<Models.DemandDetail> supplement(@Path("id") long id,
                                         @Body Models.MessageRequest request);

    @POST("api/customer/demands/{id}/cancel")
    Call<Models.DemandDetail> cancelDemand(@Path("id") long id,
                                           @Body Models.ReasonRequest request);

    @GET("api/customer/quotes/{id}")
    Call<Models.QuoteDetail> quote(@Path("id") long id);

    @POST("api/customer/quotes/{id}/accept")
    Call<Models.Acceptance> acceptQuote(@Path("id") long id,
                                        @Header("Idempotency-Key") String key,
                                        @Body Models.AcceptRequest request);

    @POST("api/customer/quotes/{id}/request-adjustment")
    Call<Void> requestAdjustment(@Path("id") long id,
                                 @Body Models.AdjustmentRequest request);

    @POST("api/customer/quotes/{id}/decline")
    Call<Void> declineQuote(@Path("id") long id,
                            @Body Models.ReasonRequest request);

    @GET("api/customer/products")
    Call<Models.Page<Models.Product>> products(@Query("q") String q,
                                               @Query("category") String category,
                                               @Query("page") int page,
                                               @Query("size") int size);

    @GET("api/customer/products/categories")
    Call<List<String>> productCategories();

    @GET("api/customer/products/{id}")
    Call<Models.Product> product(@Path("id") long id);

    @GET("api/customer/group-buys")
    Call<Models.Page<Models.GroupSummary>> groupBuys(@Query("status") String status,
                                                     @Query("scope") String scope,
                                                     @Query("page") int page,
                                                     @Query("size") int size);

    @GET("api/customer/group-buys/{id}")
    Call<Models.GroupDetail> groupBuy(@Path("id") long id);

    @POST("api/customer/group-buys/{id}/participate")
    Call<Models.GroupDetail> joinGroup(@Path("id") long id,
                                       @Header("Idempotency-Key") String key,
                                       @Body Models.JoinRequest request);

    @PUT("api/customer/group-buys/{id}/participations/{participationId}")
    Call<Models.GroupDetail> updateParticipation(@Path("id") long id,
                                                 @Path("participationId") long participationId,
                                                 @Body Models.ParticipationUpdate request);

    @DELETE("api/customer/group-buys/{id}/participations/{participationId}")
    Call<Models.GroupDetail> withdrawParticipation(@Path("id") long id,
                                                   @Path("participationId") long participationId);

    @GET("api/customer/follow-ups")
    Call<Models.Page<Models.FollowUpSummary>> followUps(@Query("page") int page,
                                                        @Query("size") int size);

    @GET("api/customer/follow-ups/{id}")
    Call<Models.FollowUpDetail> followUp(@Path("id") long id);

    @GET("api/customer/exceptions")
    Call<Models.Page<Models.ExceptionView>> exceptions(@Query("page") int page,
                                                       @Query("size") int size);

    @GET("api/customer/exceptions/{id}")
    Call<Models.ExceptionView> exception(@Path("id") long id);

    @POST("api/customer/exceptions")
    Call<Models.ExceptionView> createException(@Body Models.ExceptionCreate request);

    @POST("api/customer/exceptions/{id}/feedback")
    Call<Models.ExceptionView> exceptionFeedback(@Path("id") long id,
                                                 @Body Models.FeedbackRequest request);

    @GET("api/notifications")
    Call<Models.Page<Models.NotificationView>> notifications(@Query("unreadOnly") boolean unreadOnly,
                                                             @Query("page") int page,
                                                             @Query("size") int size);

    @GET("api/notifications/unread-count")
    Call<java.util.Map<String, Long>> unreadCount();

    @POST("api/notifications/{id}/read")
    Call<Models.NotificationView> markRead(@Path("id") long id);

    @POST("api/notifications/read-all")
    Call<java.util.Map<String, Integer>> markAllRead();

    @Multipart
    @POST("api/attachments")
    Call<Models.Attachment> upload(@Part MultipartBody.Part file);

    class LoginEnvelope {
        public Models.User user;
        public Models.Customer customer;
    }
}
