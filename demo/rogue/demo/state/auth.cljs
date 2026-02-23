(ns rogue.demo.state.auth
  "Demo application authentication adapter.

   This adapter bridges the callback-based rogue.auth.oidc library
   to the demo application's state management using multimethods."
  (:require [rogue.auth.jwt :as jwt]
            [rogue.auth.oidc :as oidc]
            [rogue.demo.state :as state]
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

(defmethod state/read ::user [_ _]
  (get-in @state/db [:auth :user]))

(defmethod state/read ::token [_ _]
  (get-in @state/db [:auth :token]))

(defmethod state/read ::access [_ _]
  (get-in @state/db [:auth :access]))

(defmethod state/read ::authenticated? [_ _]
  (get-in @state/db [:auth :authenticated]))

(defmethod state/read ::loading? [_ _]
  (get-in @state/db [:auth :loading]))

(defmethod state/read ::error [_ _]
  (get-in @state/db [:auth :error]))

;; ============================================================================
;; Write Methods - Update Auth State
;; ============================================================================

(defmethod state/write ::authenticated [_ {:keys [user token access]}]
  (transport/set-token! token)
  (swap! state/db update :auth merge
         {:user user
          :token token
          :access access
          :authenticated true
          :loading false
          :error nil}))

(defmethod state/write ::loading [_ {:keys [loading?]}]
  (swap! state/db assoc-in [:auth :loading] loading?))

(defmethod state/write ::error [_ {:keys [error]}]
  (swap! state/db update :auth merge
         {:error error
          :loading false}))

(defmethod state/write ::clear [_ _]
  (swap! state/db assoc :auth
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
       (state/write ::authenticated {:user profile
                                     :token token
                                     :access access})))

   :on-unauthenticated
   (fn []
     (state/write ::clear {}))

   :on-loading
   (fn [loading?]
     (state/write ::loading {:loading? loading?}))

   :on-error
   (fn [error-msg]
     (state/write ::error {:error error-msg}))})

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
  (swap! state/db assoc :url connection-url)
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
