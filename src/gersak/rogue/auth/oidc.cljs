(ns gersak.rogue.auth.oidc
  "OIDC client wrapper for oidc-client-ts library"
  (:require ["oidc-client-ts" :as oidc]
            [cljs-bean.core :refer [->js]]
            [gersak.rogue.auth.jwt :as jwt]
            [gersak.rogue.state :as state]))

;; ============================================================================
;; UserManager Instance
;; ============================================================================

(defonce user-manager
  (atom nil))

;; ============================================================================
;; Configuration
;; ============================================================================

(def ^:private client-id
  "EYWA OAuth2 client ID"
  "MUMADPADAKQHSDFDGFAEJZJXUSFJGFOOYTWVAUDEFVPURUOP")

(defn build-config
  "Build OIDC configuration from connection URL"
  [authority-url]
  (let [origin js/window.location.origin]
    {:authority authority-url
     :client-id client-id
     :redirect-uri (str origin "/callback")
     :post-logout-redirect-uri (str origin "/")
     :response-type "code"
     :scope "openid profile roles:uuid groups:uuid permissions"
     :automatic-silent-renew true
     :load-user-info true
     :silent-redirect-uri (str origin "/silent-callback")}))

;; ============================================================================
;; UserManager Operations
;; ============================================================================

(defn create-user-manager!
  "Create and store a new UserManager instance"
  [connection-url]
  (let [config (build-config connection-url)
        mgr (oidc/UserManager. (->js config))]
    (reset! user-manager mgr)
    (js/console.log "UserManager created for:" connection-url)
    mgr))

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
      ; (state/set-loading! true)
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

(defn signout-redirect!
  "Sign out and redirect to logout URL"
  []
  (when-let [mgr ^js @user-manager]
    ; (state/clear-auth!)
    (.signoutRedirect mgr)))

(defn handle-callback!
  "Handle OAuth callback after redirect.
   Returns a promise that resolves to the user object."
  []
  (if-let [mgr ^js @user-manager]
    (.signinRedirectCallback mgr)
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
          #_(state/set-authenticated! profile token access))))

    ;; User unloaded
    (.addUserUnloaded
      (.-events mgr)
      (fn []
        (js/console.log "OIDC Event: user_unloaded")
        #_(state/clear-auth!)))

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
        #_(state/set-error! "Session expired. Please log in again.")))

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
  "Initialize OIDC with a connection and attempt silent sign-in"
  [connection-url]
  (create-user-manager! connection-url)
  (setup-events!)
  ;; Try to restore session silently
  (-> (get-user)
      (.then (fn [user]
               (if user
                 (let [{:keys [token profile access]}
                       (jwt/process-user-token user)]
                   #_(state/set-authenticated! profile token access))
                 (signin-silent!))))))
