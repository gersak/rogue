(ns rogue.demo.state
  "Central application state management for demo app")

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

         :graphql {:loading false ; Is GraphQL request in progress?
                   :result nil ; Last GraphQL result
                   :error nil} ; Last GraphQL error
         
         :settings {:show-modal false ; Is settings modal open?
                    :loading false ; Is settings loading/saving?
                    :active-tab :profile ; Active tab (:profile, :security, :preferences)
                    :form-data {} ; Current form data
                    :original-data {} ; Original data (for cancel)
                    :errors {} ; Validation errors
                    :success nil} ; Success message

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

(defn get-token
  "Get current user token"
  []
  (get-in @app [:auth :token]))

(defn get-access
  "Get current access control data"
  []
  (get-in @app [:auth :access]))

;; =============================================================================
;; GraphQL Helper Functions
;; =============================================================================

(defn set-graphql-loading!
  "Set GraphQL loading state"
  [loading?]
  (swap! app assoc-in [:graphql :loading] loading?))

(defn set-graphql-result!
  "Set GraphQL result"
  [result]
  (swap! app update :graphql merge
         {:result result
          :loading false
          :error nil}))

(defn set-graphql-error!
  "Set GraphQL error"
  [error]
  (swap! app update :graphql merge
         {:error error
          :loading false}))

(defn clear-graphql!
  "Clear GraphQL state"
  []
  (swap! app assoc :graphql
         {:loading false
          :result nil
          :error nil}))

(defn graphql-loading?
  "Check if GraphQL request is in progress"
  []
  (get-in @app [:graphql :loading]))

(defn get-graphql-result
  "Get last GraphQL result"
  []
  (get-in @app [:graphql :result]))

(defn get-graphql-error
  "Get last GraphQL error"
  []
  (get-in @app [:graphql :error]))

;; =============================================================================
;; Settings Helper Functions
;; =============================================================================

(defn show-settings-modal!
  "Open settings modal"
  []
  (swap! app assoc-in [:settings :show-modal] true))

(defn hide-settings-modal!
  "Close settings modal"
  []
  (swap! app update :settings merge
         {:show-modal false
          :form-data {}
          :original-data {}
          :errors {}
          :success nil}))

(defn set-settings-tab!
  "Set active settings tab"
  [tab]
  (swap! app assoc-in [:settings :active-tab] tab))

(defn set-settings-form-data!
  "Set settings form data"
  [data]
  (swap! app assoc-in [:settings :form-data] data))

(defn set-settings-original-data!
  "Set original settings data (for cancel)"
  [data]
  (swap! app assoc-in [:settings :original-data] data))

(defn set-settings-loading!
  "Set settings loading state"
  [loading?]
  (swap! app assoc-in [:settings :loading] loading?))

(defn set-settings-errors!
  "Set settings validation errors"
  [errors]
  (swap! app assoc-in [:settings :errors] errors))

(defn set-settings-success!
  "Set settings success message"
  [message]
  (swap! app assoc-in [:settings :success] message))

(defn get-settings-modal-open?
  "Check if settings modal is open"
  []
  (get-in @app [:settings :show-modal]))

(defn get-settings-active-tab
  "Get active settings tab"
  []
  (get-in @app [:settings :active-tab]))

(defn get-settings-form-data
  "Get settings form data"
  []
  (get-in @app [:settings :form-data]))

(defn get-settings-errors
  "Get settings validation errors"
  []
  (get-in @app [:settings :errors]))

(defn get-settings-loading?
  "Check if settings is loading"
  []
  (get-in @app [:settings :loading]))

(defn get-settings-success
  "Get settings success message"
  []
  (get-in @app [:settings :success]))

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
