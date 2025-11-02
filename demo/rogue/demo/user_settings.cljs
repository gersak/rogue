(ns rogue.demo.user-settings
  "User settings state management and backend queries.
   
   This namespace handles:
   - Modal open/close state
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
    [rogue.demo.app :as app]
    [rogue.demo.auth :as auth]
    [rogue.graphql :as graphql]
    [rogue.transport :as transport]))

;; ============================================================================
;; State Path Helpers
;; ============================================================================

(defn- path
  "Helper to build paths into the :user-settings namespace"
  [& ks]
  (into [:user-settings] ks))

;; ============================================================================
;; Modal State Getters
;; ============================================================================

(defn modal-open? []
  (get-in @app/state (path :modal-open?)))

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

(defn password-modal-open? []
  (get-in @app/state (path :password-modal-open?)))

(declare reset-state!)

;; ============================================================================
;; Modal State Setters
;; ============================================================================

(defn show-modal! []
  (swap! app/state assoc-in (path :modal-open?) true))

(defn hide-modal! []
  (swap! app/state assoc-in (path :modal-open?) false)
  (reset-state!))

(defn show-password-modal! []
  (swap! app/state assoc-in (path :password-modal-open?) true))

(declare update-password-form!)

(defn hide-password-modal! []
  (swap! app/state assoc-in (path :password-modal-open?) false)
  ;; Reset password form when closing
  (update-password-form!
    (fn [_] {:data {:current_password ""
                    :new_password ""
                    :confirm_password ""}
             :errors {}
             :touched #{}
             :saving? false
             :success? false})))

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
  []
  (set-loading! true)
  (set-error! nil)
  (go
    (try
      (let [user-name (:sub (auth/get-user))
            query-str (graphql/queries
                        [{:query :getUser
                          :args {:name user-name}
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
            response (<! (transport/query! {:query query-str}))]
        (if-not (instance? js/Error response)
          (let [user-data (get-in response [:data :getUser])
                person-info (first (:person_info user-data))]
            (println response)
            (set-loading! false)
            (set-user! user-data)
              ;; Initialize profile form with user data
            (update-profile-form!
              (fn [form]
                (assoc form
                  :data (merge {:username (:name user-data)} person-info)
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
        (set-error! (.-message e))))))

(defn update-user-profile!
  "Update user profile information (username and person info)."
  [profile-data]
  (update-profile-form! #(assoc % :saving? true :success? false))

  (go
    (try
      (let [user (get-user)
            user-name (:sid user)
            person-info-euuid (get-in user [:person_info 0 :euuid])

              ;; Update User entity (username)
            user-mutation (graphql/mutations
                            [{:mutation :stackUser
                              :args {:name user-name}
                              :variables {:data {:name (:username profile-data)}}
                              :types {:data :UserInput}
                              :selection {:euuid nil
                                          :name nil}}])
            user-response (<! (transport/mutate! {:query (:query user-mutation)
                                                  :variables (:variables user-mutation)}))]

        (if (:ok user-response)
          (do
              ;; Update Person Info entity
            (if person-info-euuid
                ;; Update existing
              (let [person-mutation (graphql/mutations
                                      [{:mutation :slicePersonInfo
                                        :args {:euuid person-info-euuid}
                                        :variables {:data {:given_name (:given_name profile-data)
                                                           :family_name (:family_name profile-data)
                                                           :email (:email profile-data)
                                                           :phone_number (:phone_number profile-data)}}
                                        :types {:data :PersonInfoInput}
                                        :selection {:euuid nil}}])
                    person-response (<! (transport/mutate! {:query (:query person-mutation)
                                                            :variables (:variables person-mutation)}))]
                (if (:ok person-response)
                  (do
                    (update-profile-form! #(assoc % :saving? false :success? true))
                    (fetch-current-user!)
                    (js/setTimeout #(update-profile-form! (fn [f] (assoc f :success? false))) 3000))
                  (update-profile-form! #(assoc-in % [:errors :general] "Failed to update profile info"))))

                ;; Create new
              (let [person-mutation (graphql/mutations
                                      [{:mutation :stackPersonInfo
                                        :variables {:data {:given_name (:given_name profile-data)
                                                           :family_name (:family_name profile-data)
                                                           :email (:email profile-data)
                                                           :phone_number (:phone_number profile-data)
                                                           :user user-name}}
                                        :types {:data :PersonInfoInput}
                                        :selection {:euuid nil}}])
                    person-response (<! (transport/mutate! {:query (:query person-mutation)
                                                            :variables (:variables person-mutation)}))]
                (if (:ok person-response)
                  (do
                    (update-profile-form! #(assoc % :saving? false :success? true))
                    (fetch-current-user!)
                    (js/setTimeout #(update-profile-form! (fn [f] (assoc f :success? false))) 3000))
                  (update-profile-form! #(assoc-in % [:errors :general] "Failed to create profile info"))))))
          (update-profile-form! #(assoc-in % [:errors :general] "Failed to update username"))))
      (catch js/Error e
        (js/console.error "Error updating profile:" e)
        (update-profile-form! #(assoc % :saving? false))
        (update-profile-form! #(assoc-in % [:errors :general] (.-message e)))))))

(defn change-password!
  "Change user password."
  [current-password new-password]
  (update-password-form! #(assoc % :saving? true :success? false))

  (go
    (try
      (let [user (get-user)
            user-euuid (:euuid user)
            mutation (graphql/mutations
                       [{:mutation :sliceUser
                         :args {:euuid user-euuid}
                         :variables {:data {:password new-password}}
                         :types {:data :UserInput}
                         :selection {:euuid nil}}])
            response (<! (transport/mutate! {:query (:query mutation)
                                             :variables (:variables mutation)}))]

        (if (:ok response)
          (do
            (update-password-form!
              #(assoc % :saving? false :success? true
                      :data {:current_password ""
                             :new_password ""
                             :confirm_password ""}
                      :touched #{}))
            (js/setTimeout #(update-password-form! (fn [f] (assoc f :success? false))) 3000))
          (update-password-form! #(assoc-in % [:errors :current_password] "Failed to change password"))))
      (catch js/Error e
        (js/console.error "Error changing password:" e)
        (update-password-form! #(assoc % :saving? false))
        (update-password-form! #(assoc-in % [:errors :current_password] (.-message e)))))))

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

(defn handle-profile-submit [event]
  (.preventDefault event)
  (let [form (get-profile-form)
        form-data (:data form)
        errors (validate-profile-form form-data)]

      ;; Mark all fields as touched
    (update-profile-form!
      #(assoc % :touched #{:username :given_name :family_name :email :phone_number}))

    (if (empty? errors)
      (update-user-profile! form-data)
      (update-profile-form! #(assoc % :errors errors)))))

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

(defn handle-password-submit [event]
  (.preventDefault event)
  (let [form (get-password-form)
        form-data (:data form)
        errors (validate-password-form form-data)]

    ;; Mark all fields as touched
    (update-password-form!
      #(assoc % :touched #{:current_password :new_password :confirm_password}))

    (if (empty? errors)
      (do
        (change-password! (:current_password form-data)
                          (:new_password form-data))
        ;; Close modal after successful password change
        (js/setTimeout hide-password-modal! 3000))
      (update-password-form! #(assoc % :errors errors)))))

;; ============================================================================
;; Public API
;; ============================================================================

(defn init!
  "Initialize user settings - fetch current user data."
  []
  (fetch-current-user!))

(defn reset-state!
  "Reset state when closing modal."
  []
  (update-profile-form!
    (fn [_] {:data {}
             :errors {}
             :touched #{}
             :saving? false
             :success? false}))
  (update-password-form!
    (fn [_] {:data {:current_password ""
                    :new_password ""
                    :confirm_password ""}
             :errors {}
             :touched #{}
             :saving? false
             :success? false})))
