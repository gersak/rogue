(ns rogue.demo.graphql
  "GraphQL functionality for demo app"
  (:require
   [cljs.core.async :refer [go <!]]
   [rogue :as rogue]
   [rogue.demo.app :as app]
   [rogue.demo.auth :as auth]
   [rogue.demo.settings :as settings]
   [rogue.transport :as transport]))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod app/read ::loading? [_ _]
  (get-in @app/state [:graphql :loading]))

(defmethod app/read ::result [_ _]
  (get-in @app/state [:graphql :result]))

(defmethod app/read ::error [_ _]
  (get-in @app/state [:graphql :error]))

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod app/write ::loading [_ {:keys [loading?]}]
  (swap! app/state assoc-in [:graphql :loading] loading?))

(defmethod app/write ::result [_ {:keys [result]}]
  (swap! app/state update :graphql merge
         {:result result
          :loading false
          :error nil}))

(defmethod app/write ::error [_ {:keys [error]}]
  (swap! app/state update :graphql merge
         {:error error
          :loading false}))

(defmethod app/write ::clear [_ _]
  (swap! app/state assoc :graphql
         {:loading false
          :result nil
          :error nil}))

;; ============================================================================
;; Convenience Functions
;; ============================================================================

(defn loading? []
  (app/read ::loading? {}))

(defn get-result []
  (app/read ::result {}))

(defn get-error []
  (app/read ::error {}))

(defn set-loading! [loading?]
  (app/write ::loading {:loading? loading?}))

(defn set-result! [result]
  (app/write ::result {:result result}))

(defn set-error! [error]
  (app/write ::error {:error error}))

(defn clear! []
  (app/write ::clear {}))

;; =============================================================================
;; Configuration
;; =============================================================================

(defn init-graphql!
  "Initialize GraphQL with the EYWA endpoint"
  [eywa-url]
  (let [endpoint (str eywa-url "/graphql")]
    (rogue/set-endpoint! endpoint)
    (js/console.log "GraphQL endpoint configured:" endpoint)))

;; =============================================================================
;; Query Execution
;; =============================================================================

(defn execute-search-user!
  "Execute searchUser query with current auth token"
  []
  (set-loading! true)
  (clear!)

  (go
    (binding [transport/*token* (auth/get-token)
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [query-str (rogue/queries
                         [{:query :searchUser
                           :selection {:euuid nil
                                       :name nil
                                       :active nil}}])
              result (<! (rogue/query! {:query query-str}))]

          (js/console.log "Extracted Result:" result)

          (if (:ok result)
            (set-result! (:data result))
            (set-error! (or (:error result) "Unknown error"))))
        (catch js/Error e
          (js/console.error "GraphQL Error:" e)
          (set-error! (.-message e))
          (set-loading! false))))))

(defn execute-custom-query!
  "Execute a custom GraphQL query string"
  [query-string]
  (set-loading! true)
  (clear!)

  (go
    (binding [transport/*token* (auth/get-token)
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [result (<! (rogue/query! {:query query-string}))]
          (if (:ok result)
            (set-result! (:data result))
            (set-error! (or (:error result) "Unknown error"))))
        (catch js/Error e
          (js/console.error "GraphQL Error:" e)
          (set-error! (.-message e))
          (set-loading! false))))))

;; =============================================================================
;; User Settings Functions
;; =============================================================================

(defn fetch-current-user!
  "Fetch current user data and populate settings form"
  []
  (settings/set-loading! true)

  (go
    (binding [transport/*token* (auth/get-token)
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [user (auth/get-user)
              user-euuid (:euuid user)
              query-str (rogue/queries
                         [{:query :getUser
                           :args {:euuid user-euuid}
                           :selection {:euuid nil
                                       :name nil
                                       :person_info [{:selections
                                                      {:email nil
                                                       :phone_number nil
                                                       :given_name nil
                                                       :family_name nil}}]}}])
              response (<! (rogue/query! {:query query-str}))]

          (if (:ok response)
            (let [user-data (get-in response [:data :getUser])
                  person-info (first (:person_info user-data))
                  form-data {:name (:name user-data)
                             :email (:email person-info)
                             :phone_number (:phone_number person-info)
                             :euuid (:euuid user-data)}]
              (settings/set-form-data! form-data)
              (settings/set-original-data! form-data)
              (settings/set-loading! false))
            (do
              (js/console.error "Failed to fetch user:" response)
              (settings/set-loading! false))))
        (catch js/Error e
          (js/console.error "Error fetching user:" e)
          (settings/set-loading! false))))))

(defn validate-user-settings
  "Validate user settings form data"
  [form-data]
  (let [errors {}
        errors (if (empty? (:name form-data))
                 (assoc errors :name "Name is required")
                 errors)
        errors (if (and (:email form-data)
                        (not (re-matches #".+@.+" (:email form-data))))
                 (assoc errors :email "Invalid email format")
                 errors)]
    errors))

(defn save-user-settings!
  "Save user settings via GraphQL mutation"
  [form-data]
  (settings/set-loading! true)
  (settings/set-errors! {})
  (settings/set-success! nil)

  (go
    (binding [transport/*token* (auth/get-token)
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [user-euuid (:euuid form-data)
              user-mutation (rogue/mutations
                             [{:mutation :sliceUser
                               :args {:euuid user-euuid}
                               :variables {:data {:name (:name form-data)}}
                               :types {:data :UserInput}
                               :selection {:euuid nil
                                           :name nil}}])
              response (<! (rogue/mutate! {:query (:query user-mutation)
                                           :variables (:variables user-mutation)}))]

          (if (:ok response)
            (do
              (settings/set-success! "Settings saved successfully!")
              (settings/set-loading! false)
              (js/setTimeout #(settings/hide-modal!) 1500))
            (do
              (settings/set-errors! {:general "Failed to save settings"})
              (settings/set-loading! false))))
        (catch js/Error e
          (js/console.error "Error saving settings:" e)
          (settings/set-errors! {:general (.-message e)})
          (settings/set-loading! false))))))
