(ns rogue.demo.graphql
  "GraphQL functionality for demo app"
  (:require
   [cljs.core.async :refer [go <!]]
   [rogue :as rogue]
   [rogue.demo.state :as state]
   [rogue.transport :as transport]))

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
  (state/set-graphql-loading! true)
  (state/clear-graphql!)

  (go
    (binding [transport/*token* (state/get-token)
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
            (state/set-graphql-result! (:data result))
            (state/set-graphql-error! (or (:error result)
                                          "Unknown error"))))
        (catch js/Error e
          (js/console.error "GraphQL Error:" e)
          (state/set-graphql-error! (.-message e))
          (state/set-graphql-loading! false))))))

(defn execute-custom-query!
  "Execute a custom GraphQL query string"
  [query-string]
  (state/set-graphql-loading! true)
  (state/clear-graphql!)

  (go
    (binding [transport/*token* (state/get-token)
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [result (<! (rogue/query! {:query query-string}))]
          (if (:ok result)
            (state/set-graphql-result! (:data result))
            (state/set-graphql-error! (or (:error result)
                                          "Unknown error"))))
        (catch js/Error e
          (js/console.error "GraphQL Error:" e)
          (state/set-graphql-error! (.-message e))
          (state/set-graphql-loading! false))))))

;; =============================================================================
;; User Settings Functions
;; =============================================================================

(defn fetch-current-user!
  "Fetch current user data and populate settings form"
  []
  (state/set-settings-loading! true)

  (go
    (binding [transport/*token* (state/get-token)
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [user (state/get-user)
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
              (state/set-settings-form-data! form-data)
              (state/set-settings-original-data! form-data)
              (state/set-settings-loading! false))
            (do
              (js/console.error "Failed to fetch user:" response)
              (state/set-settings-loading! false))))
        (catch js/Error e
          (js/console.error "Error fetching user:" e)
          (state/set-settings-loading! false))))))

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
  (state/set-settings-loading! true)
  (state/set-settings-errors! {})
  (state/set-settings-success! nil)

  (go
    (binding [transport/*token* (state/get-token)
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
              (state/set-settings-success! "Settings saved successfully!")
              (state/set-settings-loading! false)
              (js/setTimeout #(state/hide-settings-modal!) 1500))
            (do
              (state/set-settings-errors! {:general "Failed to save settings"})
              (state/set-settings-loading! false))))
        (catch js/Error e
          (js/console.error "Error saving settings:" e)
          (state/set-settings-errors! {:general (.-message e)})
          (state/set-settings-loading! false))))))
