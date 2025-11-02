(ns rogue.demo.auth
  "Demo application authentication adapter.
   
   This adapter bridges the callback-based rogue.auth.oidc library
   to the demo application's state management using multimethods."
  (:require [rogue.auth.jwt :as jwt]
            [rogue.auth.oidc :as oidc]
            [rogue.demo.app :as app]
            [rogue.transport :as transport]))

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
;; Read Methods - Query Auth State
;; ============================================================================

(defmethod app/read ::user [_ _]
  (get-in @app/state [:auth :user]))

(defmethod app/read ::token [_ _]
  (get-in @app/state [:auth :token]))

(defmethod app/read ::access [_ _]
  (get-in @app/state [:auth :access]))

(defmethod app/read ::authenticated? [_ _]
  (get-in @app/state [:auth :authenticated]))

(defmethod app/read ::loading? [_ _]
  (get-in @app/state [:auth :loading]))

(defmethod app/read ::error [_ _]
  (get-in @app/state [:auth :error]))

;; ============================================================================
;; Write Methods - Update Auth State
;; ============================================================================

(defmethod app/write ::authenticated [_ {:keys [user token access]}]
  (transport/set-token! token)
  (swap! app/state update :auth merge
         {:user user
          :token token
          :access access
          :authenticated true
          :loading false
          :error nil}))

(defmethod app/write ::loading [_ {:keys [loading?]}]
  (swap! app/state assoc-in [:auth :loading] loading?))

(defmethod app/write ::error [_ {:keys [error]}]
  (swap! app/state update :auth merge
         {:error error
          :loading false}))

(defmethod app/write ::clear [_ _]
  (swap! app/state assoc :auth
         {:user nil
          :token nil
          :access nil
          :loading false
          :authenticated false
          :error nil}))

;; ============================================================================
;; Callbacks - Bridge OIDC Events to State
;; ============================================================================

(def ^:private callbacks
  "Callback functions that bridge OIDC events to demo state via multimethods"
  {:on-authenticated
   (fn [user token access]
     (let [profile (jwt/extract-user-profile user)]
       (app/write ::authenticated {:user profile
                                   :token token
                                   :access access})))

   :on-unauthenticated
   (fn []
     (app/write ::clear {}))

   :on-loading
   (fn [loading?]
     (app/write ::loading {:loading? loading?}))

   :on-error
   (fn [error-msg]
     (app/write ::error {:error error-msg}))})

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
  (swap! app/state assoc :url connection-url)
  (transport/set-endpoint! (str connection-url "/graphql"))
  (oidc/init!
    {:authority-url connection-url
     :client-id default-client-id
     :scopes default-scopes
     :extra-query-params {:audience default-audience}
     :storage-type :memory
     :automatic-silent-renew? true
     :silent-request-timeout 2000
     :enable-debug? false}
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

;; ============================================================================
;; Convenience Functions (Optional)
;; ============================================================================

(defn authenticated?
  "Check if user is currently authenticated"
  []
  (app/read ::authenticated? {}))

(defn loading?
  "Check if auth operation is in progress"
  []
  (app/read ::loading? {}))

(defn get-user
  "Get current user profile"
  []
  (app/read ::user {}))

(defn get-token
  "Get current user token"
  []
  (app/read ::token {}))

(defn get-access
  "Get current access control data"
  []
  (app/read ::access {}))

(defn get-error
  "Get current authentication error"
  []
  (app/read ::error {}))

(defn set-loading!
  "Set authentication loading state"
  [loading?]
  (app/write ::loading {:loading? loading?}))

(defn set-error!
  "Set authentication error"
  [error]
  (app/write ::error {:error error}))
