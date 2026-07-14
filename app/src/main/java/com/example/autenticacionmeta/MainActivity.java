package com.example.autenticacionmeta;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.facebook.AccessToken;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FacebookAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Arrays;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final List<String> FACEBOOK_PERMISSIONS =
            Arrays.asList("public_profile", "email");

    private FirebaseAuth firebaseAuth;
    private CallbackManager callbackManager;

    private MaterialButton facebookLoginButton;
    private ProgressBar progressBar;
    private TextView errorText;

    private boolean authInProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        firebaseAuth = FirebaseAuth.getInstance();
        callbackManager = CallbackManager.Factory.create();

        facebookLoginButton = findViewById(R.id.facebookLoginButton);
        progressBar = findViewById(R.id.progressBar);
        errorText = findViewById(R.id.errorText);

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser != null) {
            openProfileScreen();
            return;
        }

        registerFacebookCallback();
        facebookLoginButton.setOnClickListener(v -> startFacebookLogin());
    }

    private void registerFacebookCallback() {
        LoginManager.getInstance().registerCallback(callbackManager, new FacebookCallback<LoginResult>() {
            @Override
            public void onSuccess(LoginResult loginResult) {
                AccessToken accessToken = loginResult.getAccessToken();
                if (accessToken == null || accessToken.getToken() == null) {
                    Log.e(TAG, "Facebook login succeeded but AccessToken was null");
                    showError(getString(R.string.login_error));
                    setLoading(false);
                    return;
                }
                handleFacebookAccessToken(accessToken);
            }

            @Override
            public void onCancel() {
                Log.i(TAG, "Facebook login cancelled by user");
                showError(getString(R.string.login_cancelled));
                setLoading(false);
            }

            @Override
            public void onError(@NonNull FacebookException exception) {
                Log.e(TAG, "Facebook login error: " + exception.getClass().getSimpleName(), exception);
                showError(getString(R.string.login_error));
                setLoading(false);
            }
        });
    }

    private void startFacebookLogin() {
        if (authInProgress) {
            return;
        }

        clearError();

        if (!NetworkUtils.isNetworkAvailable(this)) {
            showError(getString(R.string.no_internet));
            return;
        }

        setLoading(true);
        LoginManager.getInstance().logInWithReadPermissions(this, FACEBOOK_PERMISSIONS);
    }

    private void handleFacebookAccessToken(@NonNull AccessToken accessToken) {
        AuthCredential credential = FacebookAuthProvider.getCredential(accessToken.getToken());
        firebaseAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        Log.i(TAG, "Firebase authentication with Facebook credential succeeded");
                        openProfileScreen();
                    } else {
                        Exception exception = task.getException();
                        Log.e(TAG, "Firebase authentication failed", exception);
                        LoginManager.getInstance().logOut();
                        showError(getString(R.string.firebase_auth_error));
                        setLoading(false);
                    }
                });
    }

    private void openProfileScreen() {
        Intent intent = new Intent(this, ProfileActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        authInProgress = loading;
        facebookLoginButton.setEnabled(!loading);
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            clearError();
        }
    }

    private void showError(@Nullable String message) {
        if (message == null || message.isEmpty()) {
            clearError();
            return;
        }
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void clearError() {
        errorText.setText("");
        errorText.setVisibility(View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        callbackManager.onActivityResult(requestCode, resultCode, data);
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onDestroy() {
        LoginManager.getInstance().unregisterCallback(callbackManager);
        super.onDestroy();
    }
}
