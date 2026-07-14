package com.example.autenticacionmeta;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.facebook.AccessToken;
import com.facebook.login.LoginManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;

public class ProfileActivity extends AppCompatActivity {

    private static final String TAG = "ProfileActivity";

    private FirebaseAuth firebaseAuth;
    private ShapeableImageView userPhoto;
    private TextView userName;
    private TextView userEmail;
    private TextView userUid;
    private TextView userProvider;
    private MaterialButton signOutButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileRoot), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseAuth = FirebaseAuth.getInstance();
        bindViews();

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            navigateToLogin();
            return;
        }

        bindUserProfile(currentUser);
        signOutButton.setOnClickListener(v -> signOut());
    }

    private void bindViews() {
        userPhoto = findViewById(R.id.userPhoto);
        userName = findViewById(R.id.userName);
        userEmail = findViewById(R.id.userEmail);
        userUid = findViewById(R.id.userUid);
        userProvider = findViewById(R.id.userProvider);
        signOutButton = findViewById(R.id.signOutButton);
    }

    private void bindUserProfile(FirebaseUser user) {
        String displayName = user.getDisplayName();
        String email = user.getEmail();
        String uid = user.getUid();
        String providerId = resolveProviderId(user);

        userName.setText(safeValue(displayName));
        userEmail.setText(safeValue(email));
        userUid.setText(safeValue(uid));
        userProvider.setText(safeValue(providerId));
        loadUserPhoto(user);
    }

    private void loadUserPhoto(FirebaseUser user) {
        Uri photoUri = resolveFacebookPhotoUri(user);
        if (photoUri == null) {
            Log.w(TAG, "No profile photo URL available for the authenticated user");
            userPhoto.setImageResource(R.drawable.bg_avatar_placeholder);
            return;
        }

        Glide.with(this)
                .load(photoUri)
                .placeholder(R.drawable.bg_avatar_placeholder)
                .error(R.drawable.bg_avatar_placeholder)
                .centerCrop()
                .into(userPhoto);
    }

    /**
     * Facebook requires an access token on Graph picture URLs; without it the API
     * returns a generic silhouette (especially for apps in Development mode).
     */
    @Nullable
    private Uri resolveFacebookPhotoUri(FirebaseUser user) {
        Uri basePhotoUrl = user.getPhotoUrl();
        if (basePhotoUrl == null) {
            for (UserInfo profile : user.getProviderData()) {
                if ("facebook.com".equals(profile.getProviderId()) && profile.getPhotoUrl() != null) {
                    basePhotoUrl = profile.getPhotoUrl();
                    break;
                }
            }
        }

        if (basePhotoUrl == null) {
            String facebookUserId = resolveFacebookUserId(user);
            if (facebookUserId == null) {
                return null;
            }
            basePhotoUrl = Uri.parse(
                    "https://graph.facebook.com/" + facebookUserId + "/picture?type=large");
        }

        AccessToken accessToken = AccessToken.getCurrentAccessToken();
        if (accessToken == null
                || accessToken.getToken() == null
                || accessToken.getToken().isEmpty()
                || accessToken.isExpired()) {
            Log.w(TAG, "Facebook AccessToken unavailable; photo may show a silhouette");
            return basePhotoUrl;
        }

        Uri.Builder builder = basePhotoUrl.buildUpon();
        if (basePhotoUrl.getQueryParameter("access_token") == null) {
            builder.appendQueryParameter("access_token", accessToken.getToken());
        }
        if (basePhotoUrl.getQueryParameter("type") == null
                && basePhotoUrl.getQueryParameter("height") == null) {
            builder.appendQueryParameter("type", "large");
        }
        return builder.build();
    }

    @Nullable
    private String resolveFacebookUserId(FirebaseUser user) {
        for (UserInfo profile : user.getProviderData()) {
            if ("facebook.com".equals(profile.getProviderId())
                    && profile.getUid() != null
                    && !profile.getUid().isEmpty()) {
                return profile.getUid();
            }
        }
        return null;
    }

    private String resolveProviderId(FirebaseUser user) {
        for (UserInfo profile : user.getProviderData()) {
            String providerId = profile.getProviderId();
            if (providerId != null
                    && !"firebase".equals(providerId)
                    && !providerId.isEmpty()) {
                return providerId;
            }
        }

        if (!user.getProviderData().isEmpty()) {
            String fallback = user.getProviderData().get(0).getProviderId();
            if (fallback != null && !fallback.isEmpty()) {
                return fallback;
            }
        }

        return getString(R.string.provider_facebook);
    }

    private String safeValue(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return getString(R.string.value_unavailable);
        }
        return value;
    }

    private void signOut() {
        Log.i(TAG, "Signing out Firebase and Facebook sessions");
        firebaseAuth.signOut();
        LoginManager.getInstance().logOut();
        navigateToLogin();
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
