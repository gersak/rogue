(ns rogue.demo.state.user-settings
  "User settings state management and backend queries.
   
   This namespace handles:
   - Modal open/close state
   - Fetching current user data (profile, roles, groups)
   - Updating user profile and person info
   - Changing password  
   - State management for settings UI
   
   All state is stored in state/db under the :user-settings key.
   
   EYWA User Model:
   - User entity: name (username), password, avatar, active, settings
   - Person Info (o2o): given_name, family_name, email, phone_number
   - Roles (m2m): User has many roles (read-only display)
   - Groups (m2m): User has many groups (read-only display)"
  (:require
   [cljs.core.async :refer [go <!]]
   [rogue.demo.state :as state]
   [rogue.demo.state.auth :as auth]
   [rogue.graphql :as graphql]
   [rogue.transport :as transport]))

;; ============================================================================
;; State Path Helpers
;; ============================================================================

;; ============================================================================
;; Read Methods - Query User Settings State
;; ============================================================================

(defmethod state/read ::modal-open? [_ _]
  (get-in @state/db [:user-settings :modal-open?]))

(defmethod state/read ::password-modal-open? [_ _]
  (get-in @state/db [:user-settings :password-modal-open?]))

(defmethod state/read ::loading? [_ _]
  (get-in @state/db [:user-settings :loading?]))

(defmethod state/read ::error [_ _]
  (get-in @state/db [:user-settings :error]))

(defmethod state/read ::current-tab [_ _]
  (get-in @state/db [:user-settings :current-tab]))

(defmethod state/read ::user [_ _]
  (get-in @state/db [:user-settings :user]))

(defmethod state/read ::profile-form [_ _]
  (get-in @state/db [:user-settings :profile-form]))

(defmethod state/read ::password-form [_ _]
  (get-in @state/db [:user-settings :password-form]))

;; ============================================================================
;; Write Methods - Update User Settings State
;; ============================================================================

(defmethod state/write ::modal-open? [_ {:keys [open?]}]
  (swap! state/db assoc-in [:user-settings :modal-open?] open?))

(defmethod state/write ::password-modal-open? [_ {:keys [open?]}]
  (swap! state/db assoc-in [:user-settings :password-modal-open?] open?))

(defmethod state/write ::loading? [_ {:keys [loading?]}]
  (swap! state/db assoc-in [:user-settings :loading?] loading?))

(defmethod state/write ::error [_ {:keys [error]}]
  (swap! state/db assoc-in [:user-settings :error] error))

(defmethod state/write ::current-tab [_ {:keys [tab]}]
  (swap! state/db assoc-in [:user-settings :current-tab] tab))

(defmethod state/write ::user [_ {:keys [user]}]
  (swap! state/db assoc-in [:user-settings :user] user))

(defmethod state/write ::profile-form [_ {:keys [update-fn]}]
  (swap! state/db update-in [:user-settings :profile-form] update-fn))

(defmethod state/write ::password-form [_ {:keys [update-fn]}]
  (swap! state/db update-in [:user-settings :password-form] update-fn))

(defn reset-state!
  "Reset state when closing modal."
  []
  (state/write ::profile-form
               {:update-fn
                (fn [_] {:data {}
                         :errors {}
                         :touched #{}
                         :saving? false
                         :success? false})})
  (state/write ::password-form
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
  (state/write ::loading? {:loading? true})
  (state/write ::error {:error nil})
  (go
    (try
      (let [user-name (:sub (state/read :rogue.demo.state.auth/user))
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
            (state/write ::loading? {:loading? false})
            (state/write ::user {:user user-data})
            ;; Initialize profile form with user data
            (state/write ::profile-form
                         {:update-fn
                          (fn [form]
                            (assoc form
                                   :data (merge {:username (:name user-data)} person-info)
                                   :errors {}
                                   :touched #{}
                                   :saving? false
                                   :success? false))}))
          (do
            (state/write ::loading? {:loading? false})
            (state/write ::error {:error (str "Failed to fetch user: " (:error response))}))))
      (catch js/Error e
        (js/console.error "Error fetching user:" e)
        (state/write ::loading? {:loading? false})
        (state/write ::error {:error (.-message e)})))))

(defn update-user-profile!
  "Update user profile information (username and person info)."
  []
  (state/write ::profile-form {:update-fn #(assoc % :saving? true :success? false)})
  (go
    (let [{euuid :euuid
           :as user} (state/read ::user nil)
          {profile-data :data} (state/read ::profile-form nil)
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
          (state/write ::profile-form {:update-fn #(assoc % :saving? false :success? true)})
          (state/write ::modal-open? {:open? false})
          (reset-state!))
        (state/write ::profile-form {:update-fn #(assoc-in % [:errors :general] "Failed to update user data!")})))))

(defn change-password!
  "Change user password - simplified without current password verification."
  [new-password]
  (state/write ::password-form {:update-fn #(assoc % :saving? true :success? false)})

  (go
    (let [user (state/read ::user {})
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
          (state/write ::password-form
                       {:update-fn
                        #(assoc % :saving? false :success? true
                                :data {:new_password ""
                                       :confirm_password ""}
                                :touched #{})})
          (state/write ::password-form {:update-fn (fn [f] (assoc f :success? false))})
          (state/write ::password-modal-open? {:open? false}))
        (state/write ::password-form {:update-fn #(assoc-in % [:errors :new_password] "Failed to change password")})))))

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
  (when (and (seq email)
             (not (re-matches #"^[^\s@]+@[^\s@]+\.[^\s@]+$" email)))
    "Invalid email format"))

(defn validate-password [password]
  (cond
    (empty? password) "Password is required"
    (< (count password) 8) "Password must be at least 8 characters"
    :else nil))

(defn has-min-length?
  "Check if password has minimum 8 characters"
  [password]
  (and (not-empty password)
       (>= (count password) 8)))

(defn has-uppercase?
  "Check if password contains at least one uppercase letter"
  [password]
  (and (not-empty password)
       (boolean (re-find #"[A-Z]" password))))

(defn has-digit?
  "Check if password contains at least one digit"
  [password]
  (and (not-empty password)
       (boolean (re-find #"[0-9]" password))))

(defn passwords-match?
  "Check if new password and confirmation match"
  [password confirm-password]
  (and (not-empty password)
       (not-empty confirm-password)
       (= password confirm-password)))

(defn password-requirements-met?
  "Check if all password requirements are satisfied"
  [form-data]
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

(defn validate-password-form
  "Validate password form - simplified without current_password"
  [form-data]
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
    (state/write ::current-tab {:tab active-id})))

(defn handle-profile-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (state/write ::profile-form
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
          (state/write ::profile-form {:update-fn #(assoc-in % [:errors field] error)})
          (state/write ::profile-form {:update-fn #(update % :errors dissoc field)}))))))

(defn handle-profile-submit [event]
  (.preventDefault event)
  (let [{:keys [data]} (state/read ::profile-form)
        errors (validate-profile-form data)]

    (if (empty? errors)
      (update-user-profile!)
      (state/write ::profile-form {:update-fn #(assoc % :errors errors)}))))

(defn handle-password-field-change [field]
  (fn [event]
    (let [value (-> event .-detail .-value)]
      (state/write ::password-form
                   {:update-fn
                    (fn [form]
                      (-> form
                          (assoc-in [:data field] value)
                          (update :touched conj field)))})

      ;; Validate field
      (let [password-form (state/read ::password-form {})
            all-data (assoc (:data password-form) field value)
            errors (validate-password-form all-data)
            field-error (get errors field)]
        (if field-error
          (state/write ::password-form {:update-fn #(assoc-in % [:errors field] field-error)})
          (state/write ::password-form {:update-fn #(update % :errors dissoc field)}))))))

(defn handle-password-submit [event]
  (.preventDefault event)
  (let [form (state/read ::password-form {})
        form-data (:data form)
        errors (validate-password-form form-data)]
    (if (empty? errors)
      (change-password! (:new_password form-data))
      (state/write ::password-form {:update-fn #(assoc % :errors errors)}))))

;; ============================================================================
;; Public API
;; ============================================================================

(defn init!
  "Initialize user settings - fetch current user data."
  []
  (fetch-current-user!))
