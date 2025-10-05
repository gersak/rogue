(ns rogue.transport
  "GraphQL transport layer.
   
   Handles HTTP communication with GraphQL endpoints:
   - Authentication token management
   - Request/response handling
   - Error handling
   - WebSocket subscriptions (future)"
  (:require
    [cljs-bean.core :refer [->js ->clj]]
    [cljs.core.async :refer [go chan <! >! put! close!]]
    [clojure.string :as str]
    [rogue.auth.jwt :as jwt]
    [rogue.graphql :as gql]))

;; Configuration
(def ^:dynamic *token* nil)
(def ^:dynamic *endpoint* nil)
(def ^:dynamic *default-headers* {"Content-Type" "application/json"})

(defn set-endpoint!
  "Set the GraphQL endpoint URL.
   Example: (set-endpoint! \"https://eywa.company.com/graphql\")"
  [url]
  (set! *endpoint* url))


(defn set-token!
  [token]
  (set! *token* token))


(defn add-auth-header
  "Add authentication header to request headers.
   Expects token from rogue.auth.jwt/extract-access or similar."
  [headers token]
  (if token
    (assoc headers "Authorization" (str "Bearer " token))
    headers))

#?(:cljs
   (defn fetch-graphql
     "Execute a GraphQL request using browser fetch API.
      
      Options:
        :token - Authentication token
        :headers - Additional headers (merged with defaults)
        :endpoint - Override default endpoint
      
      Returns a channel that will receive:
        {:ok true :data {...}} or {:ok false :error \"...\"}"
     [{:keys [query variables operation-name token headers endpoint]
       :or {token *token*}}]
     (let [ch (chan)
           endpoint (or endpoint *endpoint*)
           _ (when-not endpoint
               (throw (ex-info "GraphQL endpoint not configured. Call (set-endpoint! url) first."
                               {:endpoint endpoint})))
           headers (-> *default-headers*
                       (merge headers)
                       (add-auth-header token)
                       ->js)
           body (->js (cond-> {:query query}
                        variables (assoc :variables variables)
                        operation-name (assoc :operationName operation-name)))
           request-opts (->js {:method "POST"
                               :headers headers
                               :body (.stringify js/JSON body)})]
       (-> (js/fetch endpoint request-opts)
           (.then (fn [^js response]
                    (-> (.json response)
                        (.then (fn [^js json]
                                 (if (.-ok response)
                                   (put! ch {:ok true
                                             :data (->clj json :keywordize-keys true)})
                                   (put! ch {:ok false
                                             :status (.-status response)
                                             :error (->clj json :keywordize-keys true)}))
                                 (close! ch)))
                        (.catch (fn [^js error]
                                  (put! ch {:ok false
                                            :error (.-message error)})
                                  (close! ch))))))
           (.catch (fn [^js error]
                     (put! ch {:ok false
                               :error (.-message error)})
                     (close! ch))))
       ch)))

#?(:clj
   (defn fetch-graphql
     "Execute a GraphQL request (JVM implementation).
      Uses clj-http or similar HTTP client."
     [{:keys [query variables operation-name token headers endpoint]}]
     ;; TODO: Implement JVM HTTP client
     (throw (ex-info "JVM GraphQL fetch not implemented yet" {}))))

(defn query!
  "Execute a GraphQL query with automatic token management.
   
   Example:
     (query! {:query (gql/queries [{:query :searchUser
                                     :selection {:euuid nil :name nil}}])
              :token (jwt/extract-access @state)})"
  [opts]
  (fetch-graphql opts))

(defn mutate!
  "Execute a GraphQL mutation with automatic variable handling.
   
   Example:
     (let [{:keys [query variables]} (gql/mutations
                                       [{:mutation :createUser
                                         :variables {:user {:name \"Jane\"}}
                                         :types {:user :UserInput}
                                         :selection {:euuid nil}}])]
       (mutate! {:query query
                 :variables variables
                 :token (jwt/extract-access @state)}))"
  [{:keys [query variables token]
    :as opts}]
  (fetch-graphql (assoc opts
                   :query query
                   :variables variables
                   :token token)))

;; Helper to extract data from response
(defn extract-data
  "Extract data from GraphQL response, handling errors.
   
   Returns:
     {:ok true :data {...}} or {:ok false :errors [...]}"
  [response]
  (if (:ok response)
    (let [{:keys [data errors]} (:data response)]
      (if errors
        {:ok false
         :errors errors}
        {:ok true
         :data data}))
    {:ok false
     :error (:error response)}))

;; Convenience macro for query execution
#?(:cljs
   (defn execute-query
     "Execute a query and return a promise-like channel.
      
      Example:
        (go
          (let [result (<! (execute-query
                             (gql/queries [{:query :getUser
                                            :args {:id \"123\"}
                                            :selection {:name nil}}])
                             {:token token}))]
            (when (:ok result)
              (println (:data result)))))"
     ([query-fn] (execute-query query-fn {}))
     ([query-fn {:keys [token variables operation-name]}]
      (let [ch (chan)]
        (go
          (let [query (if (string? query-fn) query-fn (query-fn))
                result (<! (fetch-graphql {:query query
                                           :variables variables
                                           :operation-name operation-name
                                           :token token}))]
            (>! ch (extract-data result))
            (close! ch)))
        ch))))

;; Error handling helpers
(defn graphql-error?
  "Check if response contains GraphQL errors."
  [response]
  (and (not (:ok response))
       (contains? response :errors)))

(defn network-error?
  "Check if response contains network error."
  [response]
  (and (not (:ok response))
       (contains? response :error)
       (string? (:error response))))

(defn auth-error?
  "Check if error is authentication-related (401/403)."
  [response]
  (and (not (:ok response))
       (#{401 403} (:status response))))

(comment
  ;; Setup
  (set-endpoint! "https://api.example.com/graphql")

  ;; Simple query
  (go
    (let [result (<! (query! {:query (gql/queries
                                       [{:query :searchUser
                                         :selection {:id nil
                                                     :name nil}}])
                              :token "your-token-here"}))]
      (println "Result:" result)))

  ;; Mutation
  (go
    (let [{:keys [query variables]} (gql/mutations
                                      [{:mutation :createUser
                                        :variables {:user {:name "Test"}}
                                        :types {:user :UserInput}
                                        :selection {:id nil}}])
          result (<! (mutate! {:query query
                               :variables variables
                               :token "your-token-here"}))]
      (println "Mutation result:" result))))
