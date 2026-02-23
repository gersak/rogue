(ns rogue.demo.state.navigation
  "Navigation state management for sidebar and routing."
  (:require [rogue.demo.state :as state]
            [ty.router :as router]))

;; ============================================================================
;; Navigation Configuration
;; ============================================================================

(def navigation-config
  "Navigation structure with modules and their sections"
  [{:id :datasets
    :label "Datasets"
    :route ::datasets
    :sections [{:id :datasets-modeling
                :label "Modeling"
                :route ::datasets-modeling}
               {:id :datasets-graphql
                :label "GraphQL"
                :route ::datasets-graphql}]}

   {:id :robotics
    :label "Robotics"
    :route ::robotics
    :sections [{:id :robotics-locations
                :label "Locations"
                :route ::robotics-locations}
               {:id :robotics-git
                :label "GIT"
                :route ::robotics-git}
               {:id :robotics-pools
                :label "Pools"
                :route ::robotics-pools}
               {:id :robotics-robots
                :label "Robots"
                :route ::robotics-robots}
               {:id :robotics-reports
                :label "Reports"
                :route ::robotics-reports}]}

   {:id :iam
    :label "IAM"
    :route ::iam
    :sections [{:id :iam-users
                :label "Users"
                :route ::iam-users}
               {:id :iam-groups
                :label "Groups"
                :route ::iam-groups}
               {:id :iam-roles
                :label "Roles"
                :route ::iam-roles}
               {:id :iam-apps
                :label "Apps"
                :route ::iam-apps}
               {:id :iam-apis
                :label "APIs"
                :route ::iam-apis}]}])

;; ============================================================================
;; State Initialization
;; ============================================================================

(defn init-navigation-state!
  "Initialize navigation state in app state atom"
  []
  (swap! state/db assoc :navigation
         {:sidebar-open? false ;; For mobile hamburger menu
          :expanded-modules #{} ;; Set of expanded module IDs
          :active-route nil})) ;; Currently active route

;; Initialize on load
(defonce initialised?
  (do
    (init-navigation-state!)
    true))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod state/read ::sidebar-open? [_ _]
  (get-in @state/db [:navigation :sidebar-open?]))

(defmethod state/read ::expanded-modules [_ _]
  (get-in @state/db [:navigation :expanded-modules]))

(defmethod state/read ::active-route [_ _]
  (get-in @state/db [:navigation :active-route]))

(defmethod state/read ::config [_ _]
  navigation-config)

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod state/write ::toggle-sidebar [_ _]
  (swap! state/db update-in [:navigation :sidebar-open?] not))

(defmethod state/write ::open-sidebar [_ _]
  (swap! state/db assoc-in [:navigation :sidebar-open?] true))

(defmethod state/write ::close-sidebar [_ _]
  (swap! state/db assoc-in [:navigation :sidebar-open?] false))

(defmethod state/write ::toggle-module [_ {:keys [module-id]}]
  (swap! state/db update-in [:navigation :expanded-modules]
         (fn [expanded]
           (if (contains? expanded module-id)
             ;; Close the module
             #{}
             ;; Open this module and close all others
             #{module-id}))))

(defmethod state/write ::active-route [_ {:keys [route]}]
  (swap! state/db assoc-in [:navigation :active-route] route))
