(ns gersak.rogue.auth.oidc
  "OIDC client wrapper for oidc-client-ts library.
   
   Framework-agnostic EYWA authentication with callback-based API."
  (:require ["oidc-client-ts" :as oidc :refer [Log InMemoryWebStorage WebStorageStateStore]]
            [cljs-bean.core :refer [->js]]
            [gersak.rogue.auth.jwt :as jwt]))

;; ============================================================================
;; Internal State
;; ============================================================================

(defonce ^:private user-manager (atom nil))
(defonce ^:private callbacks (atom nil))

;; ============================================================================
;; Callback Helpers
;; ============================================================================

(defn- invoke-callback
  "Safely invoke optional callback"
  [callback-key & args]
  (when-let [cb (get @callbacks callback-key)]
    (apply cb args)))

(defn- invoke-required-callback
  "Invoke required callback - logs error if missing"
  [callback-key & args]
  (if-let [cb (get @callbacks callback-key)]
    (apply cb args)
    (js/console.error (str "Required callback missing: " callback-key))))

;; ============================================================================
;; Configuration
;; ============================================================================

(defn build-config
  "Build OIDC configuration from provided options"
  [{:keys [authority-url client-id scopes redirect-uri silent-redirect-uri
           post-logout-redirect-uri response-type extra-query-params
           automatic-silent-renew? silent-request-timeout storage-type enable-debug?]
    :or {scopes "openid profile"
         response-type "code"
         extra-query-params {}
         automatic-silent-renew? true
         silent-request-timeout 1200
         storage-type :memory
         enable-debug? false}}]

  (when enable-debug?
    (.setLevel Log (.-DEBUG Log))
    (.setLogger Log js/console)
    (js/console.log "🔍 OIDC Debug logging enabled"))

  (let [origin js/window.location.origin
        callback-path "/callback"
        silent-callback-path "/silent-callback"]
    #js {:authority authority-url
         :client_id client-id
         :redirect_uri (or redirect-uri (str origin callback-path))
         :silent_redirect_uri (or silent-redirect-uri (str origin silent-callback-path))
         :post_logout_redirect_uri (or post-logout-redirect-uri (str origin "/"))
         :response_type response-type
         :scope scopes
         :loadUserInfo true
         :extraQueryParams (->js extra-query-params)
         :userStore (case storage-type
                      :local (WebStorageStateStore. #js {:store js/localStorage})
                      :session (WebStorageStateStore. #js {:store js/sessionStorage})
                      :memory (WebStorageStateStore. #js {:store (InMemoryWebStorage.)})
                      (WebStorageStateStore. #js {:store (InMemoryWebStorage.)}))
         :redirectMethod "replace"
         :automaticSilentRenew automatic-silent-renew?
         :silentRequestTimeoutInSeconds (/ silent-request-timeout 1000)}))

;; ============================================================================
;; UserManager Operations
;; ============================================================================

(defn- create-user-manager!
  "Create and store UserManager instance (internal)"
  [config]
  (let [mgr (oidc/UserManager. (build-config config))]
    (.log js/console "CONFIG: " (build-config config))
    (reset! user-manager mgr)
    (js/console.log "✓ UserManager created for:" (:authority-url config))
    mgr))

(defn get-user-manager
  "Get current UserManager instance"
  []
  @user-manager)

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn- setup-events!
  "Setup OIDC event listeners (internal)"
  []
  (when-let [mgr ^js @user-manager]
    (.addUserLoaded
      (.-events mgr)
      (fn [user]
        (js/console.log "OIDC Event: user_loaded")
        (let [{:keys [token profile access]} (jwt/process-user-token user)]
          (invoke-required-callback :on-authenticated user token access))))

    (.addUserUnloaded
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: user_unloaded")
        (invoke-required-callback :on-unauthenticated)))

    (.addAccessTokenExpiring
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: token_expiring")
        (invoke-callback :on-token-expiring)))

    (.addAccessTokenExpired
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: token_expired")
        (invoke-required-callback :on-error "Session expired. Please log in again.")))

    (.addSilentRenewError
      (.-events mgr)
      (fn [error]
        (js/console.error "OIDC Event: silent_renew_error" error)
        (invoke-callback :on-silent-renew-error error)))

    (js/console.log "✓ OIDC event listeners configured")))

;; ============================================================================
;; Callback Validation
;; ============================================================================

(defn- validate-callbacks!
  "Validate required callbacks are provided"
  [cbs]
  (let [required [:on-authenticated :on-unauthenticated :on-error]
        missing (filter #(not (contains? cbs %)) required)]
    (when (seq missing)
      (throw (ex-info (str "Missing required callbacks: " (pr-str missing))
                      {:missing missing
                       :required required
                       :provided (keys cbs)})))))

;; ============================================================================
;; Public API
;; ============================================================================

(defn init!
  "Initialize OIDC authentication.
   
   Config map:
     {:authority-url \"...\"        ; Required
      :client-id \"...\"            ; Required
      :scopes \"...\"               ; Optional (default: \"openid profile\")
      :extra-query-params {}        ; Optional (default: {})
      :storage-type :memory         ; Optional: :memory, :local, :session
      :silent-request-timeout 2000  ; Optional: timeout in milliseconds (default: 10000)
      :enable-debug? false}         ; Optional (default: false)
   
   Callbacks map:
     {:on-authenticated (fn [user token access] ...)  ; Required
      :on-unauthenticated (fn [] ...)                 ; Required
      :on-error (fn [error-msg] ...)                  ; Required
      :on-loading (fn [loading?] ...)                 ; Optional
      :on-token-expiring (fn [] ...)                  ; Optional
      :on-silent-renew-error (fn [error] ...)}" ; Optional
  [config cbs]
  (validate-callbacks! cbs)
  (reset! callbacks cbs)
  (create-user-manager! config)
  (setup-events!)
  (js/console.log "✓ OIDC initialized"))

(defn signin-redirect!
  "Initiate sign-in redirect flow"
  []
  (if-let [mgr ^js @user-manager]
    (do
      (invoke-callback :on-loading true)
      (.signinRedirect mgr))
    (js/console.error "❌ No UserManager. Call init! first.")))

(defn signin-silent!
  "Attempt silent sign-in (token refresh)"
  []
  (if-let [mgr ^js @user-manager]
    (-> (.signinSilent mgr)
        (.then (fn [user]
                 (js/console.log "✓ Silent sign-in successful")
                 user))
        (.catch (fn [error]
                  (js/console.log "✗ Silent sign-in failed:" (.-message error))
                  nil)))
    (js/Promise.resolve nil)))

(defn try-restore-session!
  "Attempt to restore session from cookie"
  []
  (when-let [mgr ^js @user-manager]
    (js/console.log "Attempting to restore session...")
    (invoke-callback :on-loading true)
    (-> (.signinSilent mgr)
        (.then (fn [user]
                 (js/console.log "✓ Session restored")
                 (invoke-callback :on-loading false)
                 user))
        (.catch (fn [error]
                  (js/console.log "✗ No session to restore:" (.-message error))
                  (invoke-callback :on-loading false)
                  nil)))))

(defn signout-redirect!
  "Sign out and redirect to OIDC provider"
  []
  (if-let [mgr ^js @user-manager]
    (do
      (js/console.log "Logging out...")
      (invoke-callback :on-loading true)
      (.removeUser mgr)
      (invoke-required-callback :on-unauthenticated)
      (-> (.signoutRedirect mgr)
          (.catch (fn [error]
                    (js/console.error "❌ Logout failed:" error)
                    (invoke-callback :on-loading false)
                    (invoke-required-callback :on-error "Logout failed.")))))
    (js/console.warn "❌ Cannot logout: No UserManager")))

(defn handle-callback!
  "Handle OAuth callback after redirect"
  []
  (if-let [mgr ^js @user-manager]
    (.signinCallback mgr)
    (js/Promise.reject "No UserManager instance")))

(defn get-user
  "Get current user from storage"
  []
  (if-let [mgr ^js @user-manager]
    (.getUser mgr)
    (js/Promise.reject "No UserManager instance")))

(defn remove-user!
  "Remove user from storage"
  []
  (when-let [mgr ^js @user-manager]
    (.removeUser mgr)))

(defn destroy!
  "Cleanup resources"
  []
  (when-let [mgr ^js @user-manager]
    (.clearStaleState mgr))
  (reset! user-manager nil)
  (reset! callbacks nil)
  (js/console.log "✓ OIDC destroyed"))
