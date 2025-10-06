(ns rogue.demo.user-settings
  "User settings state management and backend queries.
   
   This namespace handles:
   - Fetching current user data (profile, roles, groups)
   - Updating user profile and person info
   - Changing password  
   - State management for settings UI
   
   All state is stored in app/state under the :user-settings key.
   
   EYWA User Model:
   - User entity: name (username), password, avatar, active, settings
   - Person Info (o2o): given_name, family_name, email, phone_number
   - Roles (m2m): User has many roles (read-only display)
   - Groups (m2m): User has many groups (read-only display)"
  (:require
   [cljs.core.async :refer [go <!]]
   [rogue :as rogue]
   [rogue.demo.app :as app]
   [rogue.transport :as transport]))

;; ============================================================================
;; State Path Helpers
;; ============================================================================

(defn- path
  "Helper to build paths into the :user-settings namespace"
  [& ks]
  (into [:user-settings] ks))

;; ============================================================================
;; State Getters
;; ============================================================================

(defn loading? []
  (get-in @app/state (path :loading?)))

(defn get-error []
  (get-in @app/state (path :error)))

(defn get-current-tab []
  (get-in @app/state (path :current-tab)))

(defn get-user []
  (get-in @app/state (path :user)))

(defn get-profile-form []
  (get-in @app/state (path :profile-form)))

(defn get-password-form []
  (get-in @app/state (path :password-form)))

;; ============================================================================
;; State Setters
;; ============================================================================

(defn set-loading! [loading?]
  (swap! app/state assoc-in (path :loading?) loading?))

(defn set-error! [error]
  (swap! app/state assoc-in (path :error) error))

(defn set-current-tab! [tab]
  (swap! app/state assoc-in (path :current-tab) tab))

(defn set-user! [user]
  (swap! app/state assoc-in (path :user) user))

(defn update-profile-form! [f]
  (swap! app/state update-in (path :profile-form) f))

(defn update-password-form! [f]
  (swap! app/state update-in (path :password-form) f))

;; ============================================================================
;; GraphQL Queries
;; ============================================================================

(defn fetch-current-user!
  "Fetch current user profile data including person_info, roles, and groups."
  [user-euuid auth-token]
  (set-loading! true)
  (set-error! nil)
  (go
    (binding [transport/*token* auth-token
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [query-str (rogue/queries
                         [{:query :getUser
                           :args {:euuid user-euuid}
                           :selection {:euuid nil
                                       :name nil
                                       :avatar nil
                                       :active nil
                                       :person_info [{:selections
                                                      {:euuid nil
                                                       :given_name nil
                                                       :family_name nil
                                                       :middle_name nil
                                                       :email nil
                                                       :phone_number nil}}]
                                       :roles [{:selections
                                                {:euuid nil
                                                 :name nil
                                                 :description nil
                                                 :active nil}}]
                                       :groups [{:selections
                                                 {:euuid nil
                                                  :name nil
                                                  :description nil
                                                  :active nil}}]}}])
              response (<! (rogue/query! {:query query-str}))]

          (if (:ok response)
            (let [user-data (get-in response [:data :getUser])
                  person-info (first (:person_info user-data))]
              (set-loading! false)
              (set-user! user-data)
              ;; Initialize profile form with user data
              (update-profile-form!
               (fn [form]
                 (assoc form
                        :data {:username (:name user-data)
                               :given_name (get person-info :given_name "")
                               :family_name (get person-info :family_name "")
                               :email (get person-info :email "")
                               :phone_number (get person-info :phone_number "")}
                        :errors {}
                        :touched #{}
                        :saving? false
                        :success? false))))
            (do
              (set-loading! false)
              (set-error! (str "Failed to fetch user: " (:error response))))))
        (catch js/Error e
          (js/console.error "Error fetching user:" e)
          (set-loading! false)
          (set-error! (.-message e)))))))

(defn update-user-profile!
  "Update user profile information (username and person info)."
  [profile-data auth-token]
  (update-profile-form! #(assoc % :saving? true :success? false))

  (go
    (binding [transport/*token* auth-token
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [user (get-user)
              user-euuid (:euuid user)
              person-info-euuid (get-in user [:person_info 0 :euuid])

              ;; Update User entity (username)
              user-mutation (rogue/mutations
                             [{:mutation :sliceUser
                               :args {:euuid user-euuid}
                               :variables {:data {:name (:username profile-data)}}
                               :types {:data :UserInput}
                               :selection {:euuid nil :name nil}}])
              user-response (<! (rogue/mutate! {:query (:query user-mutation)
                                                :variables (:variables user-mutation)}))]

          (if (:ok user-response)
            (do
              ;; Update Person Info entity
              (if person-info-euuid
                ;; Update existing
                (let [person-mutation (rogue/mutations
                                       [{:mutation :slicePersonInfo
                                         :args {:euuid person-info-euuid}
                                         :variables {:data {:given_name (:given_name profile-data)
                                                            :family_name (:family_name profile-data)
                                                            :email (:email profile-data)
                                                            :phone_number (:phone_number profile-data)}}
                                         :types {:data :PersonInfoInput}
                                         :selection {:euuid nil}}])
                      person-response (<! (rogue/mutate! {:query (:query person-mutation)
                                                          :variables (:variables person-mutation)}))]
                  (if (:ok person-response)
                    (do
                      (update-profile-form! #(assoc % :saving? false :success? true))
                      (fetch-current-user! user-euuid auth-token)
                      (js/setTimeout #(update-profile-form! (fn [f] (assoc f :success? false))) 3000))
                    (update-profile-form! #(assoc-in % [:errors :general] "Failed to update profile info"))))

                ;; Create new
                (let [person-mutation (rogue/mutations
                                       [{:mutation :stackPersonInfo
                                         :variables {:data {:given_name (:given_name profile-data)
                                                            :family_name (:family_name profile-data)
                                                            :email (:email profile-data)
                                                            :phone_number (:phone_number profile-data)
                                                            :user user-euuid}}
                                         :types {:data :PersonInfoInput}
                                         :selection {:euuid nil}}])
                      person-response (<! (rogue/mutate! {:query (:query person-mutation)
                                                          :variables (:variables person-mutation)}))]
                  (if (:ok person-response)
                    (do
                      (update-profile-form! #(assoc % :saving? false :success? true))
                      (fetch-current-user! user-euuid auth-token)
                      (js/setTimeout #(update-profile-form! (fn [f] (assoc f :success? false))) 3000))
                    (update-profile-form! #(assoc-in % [:errors :general] "Failed to create profile info"))))))
            (update-profile-form! #(assoc-in % [:errors :general] "Failed to update username"))))
        (catch js/Error e
          (js/console.error "Error updating profile:" e)
          (update-profile-form! #(assoc % :saving? false))
          (update-profile-form! #(assoc-in % [:errors :general] (.-message e))))))))

(defn change-password!
  "Change user password."
  [current-password new-password auth-token]
  (update-password-form! #(assoc % :saving? true :success? false))

  (go
    (binding [transport/*token* auth-token
              transport/*endpoint* "http://localhost:8080/graphql"]
      (try
        (let [user (get-user)
              user-euuid (:euuid user)
              mutation (rogue/mutations
                        [{:mutation :sliceUser
                          :args {:euuid user-euuid}
                          :variables {:data {:password new-password}}
                          :types {:data :UserInput}
                          :selection {:euuid nil}}])
              response (<! (rogue/mutate! {:query (:query mutation)
                                           :variables (:variables mutation)}))]

          (if (:ok response)
            (do
              (update-password-form!
               #(assoc % :saving? false :success? true
                       :data {:current_password "" :new_password "" :confirm_password ""}
                       :touched #{}))
              (js/setTimeout #(update-password-form! (fn [f] (assoc f :success? false))) 3000))
            (update-password-form! #(assoc-in % [:errors :current_password] "Failed to change password"))))
        (catch js/Error e
          (js/console.error "Error changing password:" e)
          (update-password-form! #(assoc % :saving? false))
          (update-password-form! #(assoc-in % [:errors :current_password] (.-message e))))))))

;; ============================================================================
;; Validation
;; ============================================================================

(defn validate-username [username]
  (cond
    (empty? username) "Username is required"
    (< (count username) 3) "Username must be at least 3 characters"
    (not (re-matches #"^[a-zA-Z0-9_.-]+$" username))
    "Username can only contain letters, numbers, dots, dashes, and underscores"
    :else nil))

(defn validate-email [email]
  (when (and (not (empty? email))
             (not (re-matches #"^[^\s@]+@[^\s@]+\.[^\s@]+$" email)))
    "Invalid email format"))

(defn validate-password [password]
  (cond
    (empty? password) "Password is required"
    (< (count password) 8) "Password must be at least 8 characters"
    :else nil))

(defn validate-profile-form [form-data]
  (into {}
        (filter second
                {:username (validate-username (:username form-data))
                 :email (validate-email (:email form-data))})))

(defn validate-password-form [form-data]
  (into {}
        (filter second
                {:current_password (validate-password (:current_password form-data))
                 :new_password (validate-password (:new_password form-data))
                 :confirm_password (when (not= (:new_password form-data)
                                               (:confirm_password form-data))
                                     "Passwords do not match")})))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn handle-tab-change [^js event]
  (let [active-id (-> event .-detail .-activeId)]
    (set-current-tab! active-id)))

(defn handle-profile-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (update-profile-form!
       (fn [form]
         (-> form
             (assoc-in [:data field] value)
             (update :touched conj field))))

      ;; Validate field
      (let [validation-fn (case field
                            :username validate-username
                            :email validate-email
                            (constantly nil))
            error (validation-fn value)]
        (if error
          (update-profile-form! #(assoc-in % [:errors field] error))
          (update-profile-form! #(update % :errors dissoc field)))))))

(defn handle-profile-submit [auth-token]
  (fn [event]
    (.preventDefault event)
    (let [form (get-profile-form)
          form-data (:data form)
          errors (validate-profile-form form-data)]

      ;; Mark all fields as touched
      (update-profile-form!
       #(assoc % :touched #{:username :given_name :family_name :email :phone_number}))

      (if (empty? errors)
        (update-user-profile! form-data auth-token)
        (update-profile-form! #(assoc % :errors errors))))))

(defn handle-password-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (update-password-form!
       (fn [form]
         (-> form
             (assoc-in [:data field] value)
             (update :touched conj field))))

      ;; Validate field
      (let [password-form (get-password-form)
            all-data (assoc (:data password-form) field value)
            errors (validate-password-form all-data)
            field-error (get errors field)]
        (if field-error
          (update-password-form! #(assoc-in % [:errors field] field-error))
          (update-password-form! #(update % :errors dissoc field)))))))

(defn handle-password-submit [auth-token]
  (fn [event]
    (.preventDefault event)
    (let [form (get-password-form)
          form-data (:data form)
          errors (validate-password-form form-data)]

      ;; Mark all fields as touched
      (update-password-form!
       #(assoc % :touched #{:current_password :new_password :confirm_password}))

      (if (empty? errors)
        (change-password! (:current_password form-data)
                          (:new_password form-data)
                          auth-token)
        (update-password-form! #(assoc % :errors errors))))))

;; ============================================================================
;; Public API
;; ============================================================================

(defn init!
  "Initialize user settings - fetch current user data."
  [user-euuid auth-token]
  (fetch-current-user! user-euuid auth-token))

(defn reset-state!
  "Reset state when closing modal."
  []
  (update-profile-form!
   (fn [_] {:data {} :errors {} :touched #{} :saving? false :success? false}))
  (update-password-form!
   (fn [_] {:data {:current_password "" :new_password "" :confirm_password ""}
            :errors {} :touched #{} :saving? false :success? false})))
