(ns gersak.rogue.state
  "Central application state management with single atom")

;; =============================================================================
;; State Atom
;; =============================================================================

(defonce app
  (atom {:auth {:user nil ; User profile from JWT
                :token nil ; Raw access token
                :access nil ; {:roles #{} :permissions #{} :super false}
                :loading false ; Is auth operation in progress?
                :authenticated false ; Is user authenticated?
                :error nil} ; Error message if auth failed

         :connections [] ; List of saved EYWA backend connections

         :ui {:show-add-connection false
              :theme "light"}}))

;; =============================================================================
;; Auth Helper Functions
;; =============================================================================

(defn set-authenticated!
  "Update state when user successfully authenticates"
  [user token access]
  (swap! app update :auth merge
         {:user user
          :token token
          :access access
          :authenticated true
          :loading false
          :error nil}))

(defn set-loading!
  "Set authentication loading state"
  [loading?]
  (swap! app assoc-in [:auth :loading] loading?))

(defn set-error!
  "Set authentication error message"
  [error-msg]
  (swap! app update :auth merge
         {:error error-msg
          :loading false}))

(defn clear-auth!
  "Clear all authentication state (logout)"
  []
  (swap! app assoc :auth
         {:user nil
          :token nil
          :access nil
          :loading false
          :authenticated false
          :error nil}))

(defn authenticated?
  "Check if user is currently authenticated"
  []
  (get-in @app [:auth :authenticated]))

(defn loading?
  "Check if auth operation is in progress"
  []
  (get-in @app [:auth :loading]))

(defn get-auth-error
  "Get current authentication error message"
  []
  (get-in @app [:auth :error]))

(defn get-user
  "Get current user profile"
  []
  (get-in @app [:auth :user]))

(defn get-access
  "Get current access control data"
  []
  (get-in @app [:auth :access]))

;; =============================================================================
;; Connection Helper Functions
;; =============================================================================

(defn set-connections!
  "Replace entire connections list"
  [connections]
  (swap! app assoc :connections connections))

(defn add-connection!
  "Add a new connection to the list"
  [connection]
  (swap! app update :connections conj connection))

(defn remove-connection!
  "Remove a connection by id"
  [id]
  (swap! app update :connections
         (fn [conns]
           (vec (remove #(= (:id %) id) conns)))))

(defn get-connections
  "Get all connections"
  []
  (:connections @app))

;; =============================================================================
;; UI Helper Functions
;; =============================================================================

(defn toggle-add-form!
  "Toggle the add connection form visibility"
  []
  (swap! app update-in [:ui :show-add-connection] not))

(defn set-add-form-visible!
  "Set add connection form visibility"
  [visible?]
  (swap! app assoc-in [:ui :show-add-connection] visible?))

(defn show-add-form?
  "Check if add connection form is visible"
  []
  (get-in @app [:ui :show-add-connection]))

(defn set-theme!
  "Set UI theme"
  [theme]
  (swap! app assoc-in [:ui :theme] theme))

(defn get-theme
  "Get current UI theme"
  []
  (get-in @app [:ui :theme]))

;; =============================================================================
;; Debugging Helpers
;; =============================================================================

(defn dump-state
  "Print current state to console (for debugging)"
  []
  (js/console.log "App State:" (clj->js @app)))

(defn get-state
  "Get entire application state (for debugging)"
  []
  @app)

;; Expose state globally in development mode
(when ^boolean goog.DEBUG
  (set! js/window.appState app))
