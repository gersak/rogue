(ns rogue.demo.state.iam.users
  "IAM Users list state management and backend queries.

   This namespace handles:
   - Fetching users with pagination
   - Managing users list state (items, loading, errors)
   - Infinite scroll with load more functionality

   All state is stored in state/db under the :iam/users key."
  (:require
   [cljs.core.async :refer [go <!]]
   [rogue.demo.state :as state]
   [rogue.graphql :as graphql]
   [rogue.transport :as transport]))

;; ============================================================================
;; Read Methods - Query IAM Users State
;; ============================================================================

(defmethod state/read ::items [_ _]
  (get-in @state/db [:iam/users :items]))

(defmethod state/read ::loading? [_ _]
  (get-in @state/db [:iam/users :loading?]))

(defmethod state/read ::loading-more? [_ _]
  (get-in @state/db [:iam/users :loading-more?]))

(defmethod state/read ::error [_ _]
  (get-in @state/db [:iam/users :error]))

(defmethod state/read ::has-more? [_ _]
  (get-in @state/db [:iam/users :has-more?]))

(defmethod state/read ::offset [_ _]
  (get-in @state/db [:iam/users :offset]))

(defmethod state/read ::modal-open? [_ _]
  (get-in @state/db [:iam/users :modal-open?]))

(defmethod state/read ::selected-user [_ _]
  (get-in @state/db [:iam/users :selected-user]))

(defmethod state/read ::edit-form [_ _]
  (get-in @state/db [:iam/users :edit-form]))

;; ============================================================================
;; Write Methods - Update IAM Users State
;; ============================================================================

(defmethod state/write ::items [_ {:keys [items]}]
  (swap! state/db assoc-in [:iam/users :items] items))

(defmethod state/write ::loading? [_ {:keys [loading?]}]
  (swap! state/db assoc-in [:iam/users :loading?] loading?))

(defmethod state/write ::loading-more? [_ {:keys [loading?]}]
  (swap! state/db assoc-in [:iam/users :loading-more?] loading?))

(defmethod state/write ::error [_ {:keys [error]}]
  (swap! state/db assoc-in [:iam/users :error] error))

(defmethod state/write ::has-more? [_ {:keys [has-more?]}]
  (swap! state/db assoc-in [:iam/users :has-more?] has-more?))

(defmethod state/write ::offset [_ {:keys [offset]}]
  (swap! state/db assoc-in [:iam/users :offset] offset))

;; Operation pattern for appending
(defmethod state/write ::append-items [_ {:keys [items]}]
  (swap! state/db update-in [:iam/users :items] into items))

(defmethod state/write ::modal-open? [_ {:keys [open?]}]
  (swap! state/db assoc-in [:iam/users :modal-open?] open?))

(defmethod state/write ::selected-user [_ {:keys [user]}]
  (swap! state/db assoc-in [:iam/users :selected-user] user))

(defmethod state/write ::edit-form [_ {:keys [update-fn]}]
  (swap! state/db update-in [:iam/users :edit-form] update-fn))

;; ============================================================================
;; Modal Management
;; ============================================================================

(defn open-user-modal!
  "Open edit modal for a specific user"
  [user]
  (state/write ::selected-user {:user user})
  (state/write ::edit-form
               {:update-fn
                (fn [_]
                  (let [person-info (first (:person_info user))]
                    {:data {:username (:name user)
                            :given_name (:given_name person-info)
                            :family_name (:family_name person-info)
                            :email (:email person-info)
                            :phone_number (:phone_number person-info)
                            :active (:active user)}
                     :errors {}
                     :touched #{}
                     :saving? false}))})
  (state/write ::modal-open? {:open? true}))

(defn close-user-modal!
  "Close edit modal and reset form"
  []
  (state/write ::modal-open? {:open? false})
  (state/write ::selected-user {:user nil})
  (state/write ::edit-form
               {:update-fn
                (fn [_] {:data {}
                         :errors {}
                         :touched #{}
                         :saving? false})}))

;; ============================================================================
;; Data Fetching Functions
;; ============================================================================

(defn fetch-users!
  "Fetch users with pagination"
  [offset limit]
  (let [loading-key (if (zero? offset) ::loading? ::loading-more?)]
    (state/write loading-key {:loading? true})
    (state/write ::error {:error nil})
    (go
      (try
        (let [query-str (graphql/queries
                         [{:query :searchUser
                           :args {:_offset offset
                                  :_limit limit}
                           :selection {:euuid nil
                                       :name nil
                                       :avatar nil
                                       :active nil
                                       :person_info [{:selections
                                                      {:given_name nil
                                                       :family_name nil
                                                       :email nil}}]
                                       :roles [{:selections {:name nil}}]
                                       :groups [{:selections {:name nil}}]}}])
              {users :searchUser
               :as response} (<! (transport/query! {:query query-str}))]
          (if-not (instance? js/Error response)
            (do
              (if (zero? offset)
                (state/write ::items {:items users})
                (state/write ::append-items {:items users}))
              (state/write ::offset {:offset (+ offset limit)})
              (state/write ::has-more? {:has-more? (>= (count users) limit)})
              (state/write loading-key {:loading? false}))
            (do
              (state/write loading-key {:loading? false})
              (state/write ::error {:error (str "Failed to load users: " (:error response))}))))
        (catch js/Error e
          (js/console.error "Error fetching users:" e)
          (state/write loading-key {:loading? false})
          (state/write ::error {:error (.-message e)}))))))

(defn init!
  "Initialize users list - fetch first page"
  []
  (state/write ::items {:items []})
  (state/write ::offset {:offset 0})
  (state/write ::has-more? {:has-more? true})
  (fetch-users! 0 50))

(defn load-more!
  "Load next page of users"
  []
  (when (and (state/read ::has-more?)
             (not (state/read ::loading-more?)))
    (let [offset (state/read ::offset)]
      (fetch-users! offset 50))))
