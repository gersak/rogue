(ns gersak.rogue.state
  "Central state management for the application.
   All mutable state is contained in atoms here.")

;; ============================================================================
;; State Atoms
;; ============================================================================

(defonce auth-state
  (atom {:user nil ; User profile from JWT
         :token nil ; Raw access token
         :access nil ; {:roles #{} :permissions #{} :super false}
         :loading false ; Is auth operation in progress?
         :authenticated false ; Is user authenticated?
         :error nil})) ; Error message if auth failed ; Error message if auth failed

(defonce connections
  (atom []))

(defonce ui-state
  (atom {:current-connection-id nil
         :editing-connections false
         :show-add-connection false
         :theme "light"}))

;; ============================================================================
;; State Update Functions
;; ============================================================================

(defn set-authenticated!
  "Update state when user successfully authenticates"
  [user token access]
  (swap! auth-state merge
         {:user user
          :token token
          :access access
          :authenticated true
          :loading false
          :error nil}))

(defn set-loading!
  "Set loading state (e.g., during auth redirect)"
  [loading?]
  (swap! auth-state assoc :loading loading?))

(defn set-error!
  "Set error state with message"
  [error-msg]
  (swap! auth-state merge
         {:error error-msg
          :loading false}))

(defn clear-auth!
  "Clear all authentication state (for logout)"
  []
  (reset! auth-state
          {:user nil
           :token nil
           :access nil
           :loading false
           :authenticated false
           :error nil}))

(defn authenticated?
  "Check if user is currently authenticated"
  []
  (:authenticated @auth-state))

(defn loading?
  "Check if auth operation is in progress"
  []
  (:loading @auth-state))

;; ============================================================================
;; Debugging Helpers
;; ============================================================================

(defn dump-state
  "Print current state for debugging"
  []
  (js/console.log "Auth State:" (clj->js @auth-state))
  (js/console.log "Connections:" (clj->js @connections))
  (js/console.log "UI State:" (clj->js @ui-state)))
