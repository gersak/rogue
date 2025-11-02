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

;; ============================================================================
;; Read Methods - Query User Settings State
;; ============================================================================

(defmethod app/read ::modal-open? [_ _]
  (get-in @app/state [:user-settings :modal-open?]))

(defmethod app/read ::password-modal-open? [_ _]
  (get-in @app/state [:user-settings :password-modal-open?]))

(defmethod app/read ::loading? [_ _]
  (get-in @app/state [:user-settings :loading?]))

(defmethod app/read ::error [_ _]
  (get-in @app/state [:user-settings :error]))

(defmethod app/read ::current-tab [_ _]
  (get-in @app/state [:user-settings :current-tab]))

(defmethod app/read ::user [_ _]
  (get-in @app/state [:user-settings :user]))

(defmethod app/read ::profile-form [_ _]
  (get-in @app/state [:user-settings :profile-form]))

(defmethod app/read ::password-form [_ _]
  (get-in @app/state [:user-settings :password-form]))

;; ============================================================================
;; Write Methods - Update User Settings State
;; ============================================================================

(defmethod app/write ::modal [_ {:keys [open?]}]
  (swap! app/state assoc-in [:user-settings :modal-open?] open?))

(defmethod app/write ::password-modal [_ {:keys [open?]}]
  (swap! app/state assoc-in [:user-settings :password-modal-open?] open?))

(defmethod app/write ::loading [_ {:keys [loading?]}]
  (swap! app/state assoc-in [:user-settings :loading?] loading?))

(defmethod app/write ::error [_ {:keys [error]}]
  (swap! app/state assoc-in [:user-settings :error] error))

(defmethod app/write ::current-tab [_ {:keys [tab]}]
  (swap! app/state assoc-in [:user-settings :current-tab] tab))

(defmethod app/write ::user [_ {:keys [user]}]
  (swap! app/state assoc-in [:user-settings :user] user))

(defmethod app/write ::profile-form [_ {:keys [update-fn]}]
  (swap! app/state update-in [:user-settings :profile-form] update-fn))

(defmethod app/write ::password-form [_ {:keys [update-fn]}]
  (swap! app/state update-in [:user-settings :password-form] update-fn))

(defn reset-state!
  "Reset state when closing modal."
  []
  (app/write ::profile-form
             {:update-fn
              (fn [_] {:data {}
                       :errors {}
                       :touched #{}
                       :saving? false
                       :success? false})})
  (app/write ::password-form
             {:update-fn
              (fn [_] {:data {:new_password ""
                              :confirm_password ""}
                       :errors {}
                       :touched #{}
                       :saving? false
                       :success? false})}))

(defn fetch-current-user!
  "Fetch current user profile data including person_info, roles, and groups."
  []
  (app/write ::loading {:loading? true})
  (app/write ::error {:error nil})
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
          (let [{{{person-info :person_info
                   :as user-data} :getUser} :data} response]
            (app/write ::loading {:loading? false})
            (app/write ::user {:user user-data})
            ;; Initialize profile form with user data
            (app/write ::profile-form
                       {:update-fn
                        (fn [form]
                          (assoc form
                            :data (merge {:username (:name user-data)} person-info)
                            :errors {}
                            :touched #{}
                            :saving? false
                            :success? false))}))
          (do
            (app/write ::loading {:loading? false})
            (app/write ::error {:error (str "Failed to fetch user: " (:error response))}))))
      (catch js/Error e
        (js/console.error "Error fetching user:" e)
        (app/write ::loading {:loading? false})
        (app/write ::error {:error (.-message e)})))))

(defn update-user-profile!
  "Update user profile information (username and person info)."
  []
  (app/write ::profile-form {:update-fn #(assoc % :saving? true :success? false)})
  (go
    (let [{euuid :euuid
           :as user} (app/read ::user nil)
          {profile-data :data} (app/read ::profile-form nil)
            ;; Update User entity (username)
          user-mutation (graphql/mutations
                          [{:mutation :stackUser
                            :variables {:data
                                        (merge
                                          {:euuid euuid
                                           :name (or (not-empty (:username profile-data)) (:name user))}
                                          {:person_info (select-keys
                                                          profile-data
                                                          [:given_name
                                                           :family_name
                                                           :email
                                                           :phone_number])})}
                            :types {:data :UserInput}
                            :selection {:euuid nil
                                        :name nil}}])
          mutation-promise (transport/mutate! user-mutation)
          user-response (<! mutation-promise)]
      (if-not (instance? js/Error user-response)
        (do
          (app/write ::profile-form {:update-fn #(assoc % :saving? false :success? true)})
          (app/write ::modal {:open? false})
          (reset-state!))
        (app/write ::profile-form {:update-fn #(assoc-in % [:errors :general] "Failed to update user data!")})))))

(defn change-password!
  "Change user password - simplified without current password verification."
  [new-password]
  (app/write ::password-form {:update-fn #(assoc % :saving? true :success? false)})

  (go
    (let [user (app/read ::user {})
          user-euuid (:euuid user)
          mutation (graphql/mutations
                     [{:mutation :stackUser
                       :variables {:data {:euuid user-euuid
                                          :password new-password}}
                       :types {:data :UserInput}
                       :selection {:euuid nil}}])
          response (<! (transport/mutate! {:query (:query mutation)
                                           :variables (:variables mutation)}))]
      (if-not (instance? js/Error response)
        (do
          (app/write ::password-form
                     {:update-fn
                      #(assoc % :saving? false :success? true
                              :data {:new_password ""
                                     :confirm_password ""}
                              :touched #{})})
          (app/write ::password-form {:update-fn (fn [f] (assoc f :success? false))})
          (app/write ::password-modal {:open? false}))
        (app/write ::password-form {:update-fn #(assoc-in % [:errors :new_password] "Failed to change password")})))))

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

(defn has-min-length? [password]
  "Check if password has minimum 8 characters"
  (and (not (empty? password))
       (>= (count password) 8)))

(defn has-uppercase? [password]
  "Check if password contains at least one uppercase letter"
  (and (not (empty? password))
       (boolean (re-find #"[A-Z]" password))))

(defn has-digit? [password]
  "Check if password contains at least one digit"
  (and (not (empty? password))
       (boolean (re-find #"[0-9]" password))))

(defn passwords-match? [password confirm-password]
  "Check if new password and confirmation match"
  (and (not (empty? password))
       (not (empty? confirm-password))
       (= password confirm-password)))

(defn password-requirements-met? [form-data]
  "Check if all password requirements are satisfied"
  (let [{:keys [new_password confirm_password]} form-data]
    (and (has-min-length? new_password)
         (has-uppercase? new_password)
         (has-digit? new_password)
         (passwords-match? new_password confirm_password))))

(defn validate-profile-form [form-data]
  (into {}
        (filter second
                {:username (validate-username (:username form-data))
                 :email (validate-email (:email form-data))})))

(defn validate-password-form [form-data]
  "Validate password form - simplified without current_password"
  (into {}
        (filter second
                {:new_password (when (not (has-min-length? (:new_password form-data)))
                                 "Password must meet requirements")
                 :confirm_password (when (not (passwords-match?
                                                (:new_password form-data)
                                                (:confirm_password form-data)))
                                     "Passwords do not match")})))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn handle-tab-change [^js event]
  (let [active-id (-> event .-detail .-activeId)]
    (app/write ::current-tab {:tab active-id})))

(defn handle-profile-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (app/write ::profile-form
                 {:update-fn
                  (fn [form]
                    (-> form
                        (assoc-in [:data field] value)
                        (update :touched conj field)))})

      ;; Validate field
      (let [validation-fn (case field
                            :username validate-username
                            :email validate-email
                            (constantly nil))
            error (validation-fn value)]
        (if error
          (app/write ::profile-form {:update-fn #(assoc-in % [:errors field] error)})
          (app/write ::profile-form {:update-fn #(update % :errors dissoc field)}))))))

(defn handle-profile-submit [event]
  (.preventDefault event)
  (let [{:keys [data]} (app/read ::profile-form)
        errors (validate-profile-form data)]

    (if (empty? errors)
      (update-user-profile!)
      (app/write ::profile-form {:update-fn #(assoc % :errors errors)}))))

(defn handle-password-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (app/write ::password-form
                 {:update-fn
                  (fn [form]
                    (-> form
                        (assoc-in [:data field] value)
                        (update :touched conj field)))})

      ;; Validate field
      (let [password-form (app/read ::password-form {})
            all-data (assoc (:data password-form) field value)
            errors (validate-password-form all-data)
            field-error (get errors field)]
        (if field-error
          (app/write ::password-form {:update-fn #(assoc-in % [:errors field] field-error)})
          (app/write ::password-form {:update-fn #(update % :errors dissoc field)}))))))

(defn handle-password-submit [event]
  (.preventDefault event)
  (let [form (app/read ::password-form {})
        form-data (:data form)
        errors (validate-password-form form-data)]
    (if (empty? errors)
      (change-password! (:new_password form-data))
      (app/write ::password-form {:update-fn #(assoc % :errors errors)}))))

;; ============================================================================
;; Public API
;; ============================================================================

(defn init!
  "Initialize user settings - fetch current user data."
  []
  (fetch-current-user!))


