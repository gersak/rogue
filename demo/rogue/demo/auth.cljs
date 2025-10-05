(ns rogue.demo.auth
  "Demo application authentication adapter.
   
   This adapter bridges the callback-based rogue.auth.oidc library
   to the demo application's state management."
  (:require [rogue.auth.jwt :as jwt]
            [rogue.auth.oidc :as oidc]
            [rogue.demo.state :as state]))

;; ============================================================================
;; EYWA Configuration
;; ============================================================================

(def ^:private default-client-id
  "Default EYWA client ID for demo app"
  "MUMADPADAKQHSDFDGFAEJZJXUSFJGFOOYTWVAUDEFVPURUOP")

(def ^:private default-scopes
  "Default EYWA scopes"
  "openid profile roles:uuid groups:uuid permissions super")

(def ^:private default-audience
  "Default EYWA API audience"
  "https://www.blipkit.io")

;; ============================================================================
;; Callbacks - Bridge to Demo State
;; ============================================================================

(def callbacks
  "Callback functions that bridge OIDC events to demo state"
  {:on-authenticated
   (fn [user token access]
     ;; Extract user profile and access control
     (let [profile (jwt/extract-user-profile user)]
       (state/set-authenticated! profile token access)))

   :on-unauthenticated
   (fn []
     (state/clear-auth!))

   :on-loading
   (fn [loading?]
     (state/set-loading! loading?))

   :on-error
   (fn [error-msg]
     (state/set-error! error-msg))})

;; ============================================================================
;; Public API
;; ============================================================================

(defn init!
  "Initialize EYWA authentication for the demo app.
   
   Parameters:
   - connection-url: EYWA instance URL (e.g., 'https://eywa.example.com')
   
   This function configures OIDC with EYWA-specific defaults and connects
   the callbacks to the demo application state."
  [connection-url]
  (swap! state/app assoc :url connection-url)
  (oidc/init!
    {:authority-url connection-url
     :client-id default-client-id
     :scopes default-scopes
     :extra-query-params {:audience default-audience}
     :storage-type :memory
     :automatic-silent-renew? true
     :silent-request-timeout 2000
     :enable-debug? true}
    callbacks))

(defn signin!
  "Initiate sign-in flow"
  []
  (oidc/signin-redirect!))

(defn signout!
  "Sign out the current user"
  []
  (oidc/signout-redirect!))

(defn handle-callback!
  "Handle OAuth callback after redirect"
  []
  (oidc/handle-callback!))

(defn try-restore-session!
  "Attempt to restore session from cookie"
  []
  (oidc/try-restore-session!))
