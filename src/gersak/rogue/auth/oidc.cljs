(ns gersak.rogue.auth.oidc
  "OIDC client wrapper for oidc-client-ts library"
  (:require ["oidc-client-ts" :as oidc :refer [Log InMemoryWebStorage WebStorageStateStore]]
            [cljs-bean.core :refer [->js]]
            [gersak.rogue.auth.jwt :as jwt]
            [gersak.rogue.state :as state]))

;; ============================================================================
;; Debug Logging
;; ============================================================================

;; Enable OIDC client debugging (set to false to disable)
(when true
  (.setLevel Log (.-DEBUG Log))
  (.setLogger Log js/console)
  (js/console.log "🔍 OIDC Debug logging enabled"))

;; ============================================================================
;; UserManager Instance
;; ============================================================================

;; ============================================================================
;; UserManager Instance
;; ============================================================================

(defonce user-manager
  (atom nil))

;; ============================================================================
;; Configuration
;; ============================================================================

(def ^:private client-id
  "MUMADPADAKQHSDFDGFAEJZJXUSFJGFOOYTWVAUDEFVPURUOP")

(defn build-config
  "Build OIDC configuration from connection URL with in-memory storage"
  [authority-url]
  (let [origin js/window.location.origin]
    #js {:authority authority-url
         :client_id client-id
         :redirect_uri (str origin "/callback")
         :silent_redirect_uri (str origin "/silent-callback")
         :post_logout_redirect_uri (str origin "/")
         :response_type "code"
         :scope "openid profile roles:uuid groups:uuid permissions super"
         :loadUserInfo true
         :extraQueryParams #js {:audience "https://www.blipkit.io"}

         ;; Use in-memory storage for tokens (no persistence)
         :userStore (WebStorageStateStore. #js {:store (InMemoryWebStorage.)})
         :redirectMethod "replace"

         ;; Enable automatic silent token renewal via cookie
         :automaticSilentRenew true}))

;; ============================================================================
;; UserManager Operations
;; ============================================================================

(defn create-user-manager!
  "Create and store a new UserManager instance"
  [connection-url]
  (if-let [mgr @user-manager]
    mgr
    (let [config (build-config connection-url)
          mgr (oidc/UserManager. config)]
      (reset! user-manager mgr)
      (js/console.log "UserManager created for:" connection-url)
      mgr)))

(defn get-user-manager
  "Get the current UserManager instance"
  []
  @user-manager)

;; ============================================================================
;; Authentication Flow
;; ============================================================================

(defn signin-redirect!
  "Initiate sign-in redirect flow"
  []
  (if-let [mgr ^js @user-manager]
    (do
      (state/set-loading! true)
      (.signinRedirect mgr))
    (js/console.error "No UserManager instance. Call create-user-manager! first.")))

(defn signin-silent!
  "Attempt silent sign-in (token refresh)"
  []
  (when-let [mgr ^js @user-manager]
    (-> (.signinSilent mgr)
        (.then (fn [user]
                 (js/console.log "Silent sign-in successful")
                 user))
        (.catch (fn [error]
                  (js/console.warn "Silent sign-in failed:" error)
                  nil)))))

(defn try-restore-session!
  "Attempt to restore session from httpOnly cookie on page load.
   This is called on app initialization to check if user has an active session."
  []
  (when-not (state/loading?)
    (when-let [mgr ^js @user-manager]
      (js/console.log "Attempting to restore session from cookie...")
      (state/set-loading! true)
      (-> (.signinSilent mgr)
          (.then (fn [user]
                   (js/console.log "✓ Session restored from cookie")
                   (state/set-loading! false)))
          (.catch (fn [error]
                    (js/console.log "✗ No valid session to restore" error)
                    (state/set-loading! false)
                    nil))))))

(defn signout-redirect!
  "Sign out: clear local state, remove user, and redirect to EYWA logout"
  []
  (if-let [mgr ^js @user-manager]
    (do
      (js/console.log "Logging out...")
      (state/set-loading! true)

      ;; Remove user from memory storage
      (.removeUser mgr)

      ;; Clear local state
      (state/clear-auth!)

      ;; Redirect to EYWA logout (which will invalidate cookie and redirect back)
      (-> (.signoutRedirect mgr)
          (.catch (fn [error]
                    (js/console.error "Logout redirect failed:" error)
                    (state/set-loading! false)
                    (state/set-error! "Logout failed. Please try again.")))))
    (js/console.warn "Cannot logout: No UserManager instance")))

(defn handle-callback!
  "Handle OAuth callback after redirect.
   Returns a promise that resolves to the user object."
  []
  (if-let [mgr ^js @user-manager]
    (.signinCallback mgr)
    (js/Promise.reject "No UserManager instance")))

(defn get-user
  "Get current user from storage. Returns a promise."
  []
  (if-let [mgr ^js @user-manager]
    (.getUser mgr)
    (js/Promise.resolve nil)))

(defn remove-user!
  "Remove user from storage"
  []
  (when-let [mgr ^js @user-manager]
    (.removeUser mgr)))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn setup-events!
  "Setup OIDC event listeners for automatic state management"
  []
  (when-let [mgr ^js @user-manager]
    ;; User loaded (includes silent renew)
    (.addUserLoaded
      (.-events mgr)
      (fn [user]
        (js/console.log "OIDC Event: user_loaded")
        ;; Re-process token on reload
        (let [{:keys [token profile access]}
              (jwt/process-user-token user)]
          (state/set-authenticated! profile token access))))

    ;; User unloaded
    (.addUserUnloaded
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: user_unloaded")
        (state/clear-auth!)))

    ;; Access token expiring
    (.addAccessTokenExpiring
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: token_expiring")
        ;; Silent renew is automatic if configured
        ))

    ;; Access token expired
    (.addAccessTokenExpired
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: token_expired")
        (state/set-error! "Session expired. Please log in again.")))

    ;; Silent renew error
    (.addSilentRenewError
      (.-events mgr)
      (fn [error]
        (js/console.error "OIDC Event: silent_renew_error" error)))

    (js/console.log "OIDC events configured")))

;; ============================================================================
;; Initialization
;; ============================================================================

(defn init!
  "Initialize OIDC with a connection and attempt to restore session from cookie"
  [connection-url]
  (create-user-manager! connection-url)
  (setup-events!)
  ;; Try to restore session via cookie-based silent sign-in
  (try-restore-session!))
