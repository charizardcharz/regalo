/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Main;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import net.arcatanium.regalo.service.AuthService;
import net.arcatanium.regalo.service.AuthService.LocalAccountLookupStatus;
import net.arcatanium.regalo.ui.RegaloBrandComponent;
import net.arcatanium.regalo.ui.ThemeToggleSupport;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Route(value = "login", autoLayout = false)
@PageTitle("Regalo · Let's make wishes!")
@AnonymousAllowed
public class LoginView extends Div implements BeforeEnterObserver {

    private static final String GOOGLE_SVG = """
            <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
                <path fill="#4285F4" d="M23.49 12.27c0-.79-.07-1.54-.2-2.27H12v4.3h6.45a5.52 5.52 0 0 1-2.39 3.62v3h3.87c2.26-2.08 3.56-5.15 3.56-8.65z"/>
                <path fill="#34A853" d="M12 24c3.24 0 5.95-1.07 7.93-2.91l-3.87-3c-1.07.72-2.45 1.15-4.06 1.15-3.12 0-5.77-2.11-6.72-4.95H1.28v3.1A12 12 0 0 0 12 24z"/>
                <path fill="#FBBC05" d="M5.28 14.29A7.22 7.22 0 0 1 4.9 12c0-.79.14-1.57.38-2.29V6.61H1.28A12 12 0 0 0 0 12c0 1.94.46 3.77 1.28 5.39l4-3.1z"/>
                <path fill="#EA4335" d="M12 4.76c1.76 0 3.34.61 4.58 1.8l3.44-3.44C17.95 1.19 15.24 0 12 0A12 12 0 0 0 1.28 6.61l4 3.1c.95-2.84 3.6-4.95 6.72-4.95z"/>
            </svg>
            """;

    private static final String APPLE_SVG = """
            <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                <path d="M16.365 1.43c0 1.14-.493 2.27-1.177 3.08-.744.9-1.99 1.57-2.987 1.57-.12 0-.23-.02-.3-.03-.01-.06-.04-.22-.04-.39 0-1.15.572-2.27 1.206-2.98.804-.94 2.142-1.64 3.248-1.68.03.13.05.28.05.43zm4.565 15.71c-.03.07-.463 1.58-1.518 3.12-.945 1.34-1.94 2.71-3.43 2.71-1.517 0-1.9-.88-3.63-.88-1.698 0-2.302.91-3.67.91-1.377 0-2.332-1.26-3.428-2.8-1.287-1.82-2.323-4.63-2.323-7.28 0-4.28 2.797-6.55 5.552-6.55 1.448 0 2.675.95 3.6.95.865 0 2.222-1.01 3.902-1.01.613 0 2.886.06 4.374 2.19-.13.09-2.383 1.37-2.383 4.19 0 3.26 2.854 4.42 2.955 4.45z"/>
            </svg>
            """;

    private static final String FACEBOOK_SVG = """
            <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                <path d="M24 12.073C24 5.405 18.627 0 12 0S0 5.405 0 12.073C0 18.1 4.388 23.094 10.125 24v-8.437H7.078v-3.49h3.047V9.41c0-3.025 1.792-4.697 4.533-4.697 1.312 0 2.686.235 2.686.235v2.971H15.83c-1.491 0-1.956.93-1.956 1.886v2.267h3.328l-.532 3.49h-2.796V24C19.612 23.094 24 18.1 24 12.073z"/>
            </svg>
            """;

    private final AuthService authService;
    private final Div alertContainer = new Div();

    private VerticalLayout signInForm;
    private VerticalLayout signUpForm;

    private TextField signInEmailField;
    private PasswordField signInPasswordField;

    private TextField firstNameField;
    private TextField lastNameField;
    private TextField preferredNameField;
    private EmailField signUpEmailField;
    private PasswordField signUpPasswordField;

    public LoginView(AuthService authService) {
        this.authService = authService;

        addClassName("regalo-auth-page");

        // Topbar
        Header topbar = new Header();
        topbar.addClassName("regalo-auth-topbar");
        Button themeToggle = ThemeToggleSupport.createToggleButton(false);
        themeToggle.setWidth("auto");
        topbar.add(RegaloBrandComponent.createBrandStatic(), themeToggle);

        // Centered Auth Card
        Main main = new Main();
        main.addClassName("regalo-auth-main");

        Div card = new Div();
        card.addClassName("regalo-auth-card");

        // Header
        Div header = new Div();
        header.addClassName("regalo-auth-header");

        H1 title = new H1("Let's make wishes!");
        title.addClassName("regalo-auth-title");

        Paragraph subtitle = new Paragraph("Organize your wishes and share the joy.");
        subtitle.addClassName("regalo-auth-subtitle");

        header.add(title, subtitle);
        card.add(header, alertContainer);

        // Default Email + Password Section (with automatic Sign Up flow)
        if (authService.isLocalAuthEnabled()) {
            signInForm = buildSignInForm();
            signUpForm = buildSignUpForm();
            signUpForm.setVisible(false);
            card.add(signInForm, signUpForm);
            card.add(createDivider("OR"));
        }

        // All OAuth2 Options below OR separator
        card.add(buildOAuthSection());

        // Only show Sign in as Dev when in dev mode
        if (authService.isDevAuthEnabled()) {
            card.add(createDivider("Local Dev Mode"));
            card.add(buildDevLoginSection());
        }

        main.add(card);
        add(topbar, main);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!authService.isAuthEnabled() || authService.isAuthenticated()) {
            event.forwardTo(WishlistDirectoryView.class);
            return;
        }

        String currentPath = event.getLocation().getPath();
        if (!"login".equals(currentPath)) {
            String intendedTarget = "/" + event.getLocation().getPathWithQueryParameters();
            authService.rememberPostLoginRedirect(intendedTarget);
            event.forwardTo(LoginView.class);
            return;
        }

        Map<String, List<String>> params = event.getLocation().getQueryParameters().getParameters();
        if (params.containsKey("error")) {
            showAlert("Authentication failed. Please try signing in again.", "regalo-alert-danger");
        } else if (params.containsKey("logout")) {
            showAlert("You have been signed out.", "regalo-alert-teal");
        }
    }

    private VerticalLayout buildSignInForm() {
        VerticalLayout form = new VerticalLayout();
        form.setPadding(false);
        form.setSpacing(false);
        form.getStyle().set("gap", "0.75rem");
        form.setWidthFull();

        signInEmailField = new TextField("Email");
        signInEmailField.setWidthFull();
        signInEmailField.setPlaceholder("you@example.com");
        signInEmailField.setRequiredIndicatorVisible(true);

        signInPasswordField = new PasswordField("Password");
        signInPasswordField.setWidthFull();
        signInPasswordField.setPlaceholder("Enter your password");
        signInPasswordField.setRequiredIndicatorVisible(true);

        Button signInButton = new Button("Sign In", e -> handleSignInSubmit());
        signInButton.addClassName("regalo-primary-btn");
        signInButton.setWidthFull();

        signInEmailField.addKeyDownListener(Key.ENTER, e -> handleSignInSubmit());
        signInPasswordField.addKeyDownListener(Key.ENTER, e -> handleSignInSubmit());

        form.add(signInEmailField, signInPasswordField, signInButton);

        if (authService.isLocalRegistrationEnabled()) {
            Button goToSignUpBtn = new Button("New to Regalo? Sign up!", e -> {
                clearAlert();
                switchToSignUp(signInEmailField.getValue(), signInPasswordField.getValue(), false);
            });
            goToSignUpBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            goToSignUpBtn.addClassName("regalo-auth-switch-btn");

            Div centeredRow = new Div(goToSignUpBtn);
            centeredRow.addClassName("regalo-auth-switch-row");
            form.add(centeredRow);
        }

        return form;
    }

    private VerticalLayout buildSignUpForm() {
        VerticalLayout form = new VerticalLayout();
        form.setPadding(false);
        form.setSpacing(false);
        form.getStyle().set("gap", "0.7rem");
        form.setWidthFull();

        firstNameField = new TextField("First Name");
        firstNameField.setWidthFull();
        firstNameField.setPlaceholder("First name");
        firstNameField.setRequiredIndicatorVisible(true);

        lastNameField = new TextField("Last Name");
        lastNameField.setWidthFull();
        lastNameField.setPlaceholder("Last name");
        lastNameField.setRequiredIndicatorVisible(true);

        HorizontalLayout nameRow = new HorizontalLayout(firstNameField, lastNameField);
        nameRow.setWidthFull();
        nameRow.setPadding(false);
        nameRow.setSpacing(true);

        preferredNameField = new TextField("Preferred Name");
        preferredNameField.setWidthFull();
        preferredNameField.setPlaceholder("Optional — defaults to your First Name");

        signUpEmailField = new EmailField("Email Address");
        signUpEmailField.setWidthFull();
        signUpEmailField.setPlaceholder("you@example.com");
        signUpEmailField.setRequiredIndicatorVisible(true);
        signUpEmailField.setErrorMessage("Please enter a valid email address");

        signUpPasswordField = new PasswordField("Password");
        signUpPasswordField.setWidthFull();
        signUpPasswordField.setPlaceholder("At least 8 characters");
        signUpPasswordField.setRequiredIndicatorVisible(true);

        Button signUpButton = new Button("Sign Up", e -> handleSignUpSubmit());
        signUpButton.addClassName("regalo-primary-btn");
        signUpButton.setWidthFull();

        signUpPasswordField.addKeyDownListener(Key.ENTER, e -> handleSignUpSubmit());

        Button backToSignInBtn = new Button("Already have an account? Back to Sign In", e -> {
            clearAlert();
            switchToSignIn();
        });
        backToSignInBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        backToSignInBtn.addClassName("regalo-auth-switch-btn");

        Div centeredRow = new Div(backToSignInBtn);
        centeredRow.addClassName("regalo-auth-switch-row");

        form.add(nameRow, preferredNameField, signUpEmailField, signUpPasswordField, signUpButton, centeredRow);
        return form;
    }

    private void handleSignInSubmit() {
        clearAlert();
        String email = signInEmailField.getValue() != null ? signInEmailField.getValue().trim() : "";
        String password = signInPasswordField.getValue() != null ? signInPasswordField.getValue() : "";

        if (!StringUtils.hasText(email)) {
            showAlert("Please enter your email address.", "regalo-alert-danger");
            signInEmailField.focus();
            return;
        }

        LocalAccountLookupStatus status = authService.lookupAccount(email);
        if (status == LocalAccountLookupStatus.NOT_FOUND) {
            if (authService.isLocalRegistrationEnabled()) {
                switchToSignUp(email, password, true);
                return;
            }
            showAlert("Invalid email or password.", "regalo-alert-danger");
            return;
        }

        if (status == LocalAccountLookupStatus.OAUTH_ONLY_ACCOUNT) {
            showAlert(
                    "An account for that email is registered via OAuth. Please sign in using Google, Apple, or Meta / Facebook below.",
                    "regalo-alert-marigold");
            return;
        }

        if (!StringUtils.hasText(password)) {
            showAlert("Please enter your password.", "regalo-alert-danger");
            signInPasswordField.focus();
            return;
        }

        try {
            String target = authService.authenticateLocal(email, password);
            UI.getCurrent().getPage().setLocation(target);
        } catch (AuthenticationException | IllegalStateException ex) {
            showAlert("Invalid email or password.", "regalo-alert-danger");
            signInPasswordField.clear();
            signInPasswordField.focus();
        }
    }

    private void handleSignUpSubmit() {
        clearAlert();
        try {
            String target = authService.registerAndAuthenticateLocal(
                    firstNameField.getValue(),
                    lastNameField.getValue(),
                    preferredNameField.getValue(),
                    signUpEmailField.getValue(),
                    signUpPasswordField.getValue());
            UI.getCurrent().getPage().setLocation(target);
        } catch (IllegalArgumentException | IllegalStateException | AuthenticationException ex) {
            showAlert(ex.getMessage(), "regalo-alert-danger");
        }
    }

    private void switchToSignUp(String prefillEmail, String prefillPassword, boolean autoTriggered) {
        signInForm.setVisible(false);
        signUpForm.setVisible(true);

        if (StringUtils.hasText(prefillEmail) && prefillEmail.contains("@")) {
            signUpEmailField.setValue(prefillEmail.trim());
        } else {
            signUpEmailField.clear();
        }
        if (StringUtils.hasText(prefillPassword)) {
            signUpPasswordField.setValue(prefillPassword);
        }

        if (autoTriggered) {
            showAlert(
                    "We didn't find an existing account for \"" + prefillEmail.trim()
                            + "\". Finish signing up below!",
                    "regalo-alert-teal");
        }
        firstNameField.focus();
    }

    private void switchToSignIn() {
        signUpForm.setVisible(false);
        signInForm.setVisible(true);
        signInEmailField.focus();
    }

    private Div buildOAuthSection() {
        Div list = new Div();
        list.addClassName("regalo-oauth-list");

        list.add(createOAuthControl(
                authService.isGoogleConfigured(),
                "/oauth2/authorization/google",
                "Continue with Google",
                "regalo-oauth-google",
                GOOGLE_SVG,
                "Google Sign-In is not configured yet. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET."));

        list.add(createOAuthControl(
                authService.isAppleConfigured(),
                "/oauth2/authorization/apple",
                "Continue with Apple",
                "regalo-oauth-apple",
                APPLE_SVG,
                "Sign in with Apple is not configured yet. Set APPLE_CLIENT_ID and APPLE_CLIENT_SECRET."));

        list.add(createOAuthControl(
                authService.isFacebookConfigured(),
                "/oauth2/authorization/facebook",
                "Continue with Meta / Facebook",
                "regalo-oauth-facebook",
                FACEBOOK_SVG,
                "Meta / Facebook Login is not configured yet. Set FACEBOOK_CLIENT_ID and FACEBOOK_CLIENT_SECRET."));

        return list;
    }

    private Component createOAuthControl(
            boolean configured,
            String href,
            String label,
            String providerClass,
            String svgMarkup,
            String unconfiguredMessage) {
        if (configured) {
            Anchor anchor = new Anchor(href);
            anchor.getElement().setAttribute("router-ignore", true);
            anchor.addClassName("regalo-oauth-btn");
            anchor.addClassName(providerClass);
            anchor.add(new Html(svgMarkup.trim()), new Span(label));
            return anchor;
        }

        Div button = new Div(new Html(svgMarkup.trim()), new Span(label));
        button.addClassName("regalo-oauth-btn");
        button.addClassName(providerClass);
        button.getElement().setAttribute("role", "button");
        button.getElement().setAttribute("tabindex", "0");
        button.addClickListener(e -> showAlert(unconfiguredMessage, "regalo-alert-marigold"));
        return button;
    }

    private Button buildDevLoginSection() {
        Button devSignInButton = new Button("Sign in as Dev", e -> {
            try {
                String target = authService.authenticateDev("Dev User");
                UI.getCurrent().getPage().setLocation(target);
            } catch (IllegalStateException ex) {
                showAlert(ex.getMessage(), "regalo-alert-danger");
            }
        });
        devSignInButton.addClassName("regalo-outline-btn");
        devSignInButton.setWidthFull();
        return devSignInButton;
    }

    private Div createDivider(String text) {
        Div divider = new Div(new Span(text));
        divider.addClassName("regalo-divider");
        return divider;
    }

    private void showAlert(String message, String variantClass) {
        alertContainer.removeAll();
        Div alert = new Div(new Span(message));
        alert.addClassName("regalo-alert");
        alert.addClassName(variantClass);
        alert.getElement().setAttribute("role", "alert");
        alertContainer.add(alert);
    }

    private void clearAlert() {
        alertContainer.removeAll();
    }
}
