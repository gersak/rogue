(ns rogue.graphql
  "GraphQL query builder.
   
   Provides a DSL for building GraphQL queries, mutations, and subscriptions
   using Clojure data structures.
   
   Usage:
     (require '[rogue.graphql :as gql])
     
     ;; Build a query
     (gql/queries
       [{:query :searchUser
         :args {:name \"John\"}
         :selection {:id nil
                     :name nil
                     :email nil}}])
     
     ;; Build mutations with variables
     (gql/mutations
       [{:mutation :createUser
         :variables {:user {:name \"Jane\"}}
         :types {:user :UserInput}
         :selection {:id nil}}])"
  (:require
    #?(:cljs goog.string.format)
    clojure.set
    clojure.string))

(def ^:dynamic *variable-bindings* nil)
(def ^:dynamic *with-indent* true)
(def ^:dynamic *indent* "  ")
(def ^:dynamic *level* 0)

(defprotocol GraphQLTransformProtocol
  "Protocol for converting between Clojure data structures and GraphQL syntax."
  (->graphql [this] [this params])
  (<-graphql [this]))

(def f #?(:clj format
          :cljs goog.string.format))

(def j clojure.string/join)

(def generate-indent
  (memoize
    (fn [level]
      (j (repeat level *indent*)))))

(defn indent-lines [level lines]
  (str
    (generate-indent level)
    (j (str \newline (generate-indent level)) lines)))

(defn indent [level text]
  (indent-lines level (clojure.string/split-lines text)))

(extend-type nil
  GraphQLTransformProtocol
  (->graphql [_] "")
  (<-graphql [_] nil))

(defn- map->graphql
  [this]
  (str
    \{
    (j " "
       (reduce-kv
         (fn [r k v]
           (conj r (str (name k) \: (->graphql v))))
         []
         this))
    \}))

(defn- seq->graphql
  [this]
  (str \[ (j " " (mapv ->graphql this)) \]))

(extend-protocol GraphQLTransformProtocol
  #?(:clj String :cljs string)
  (->graphql [this] (pr-str this))
  (<-graphql [this] this)
  #?(:clj java.lang.Number :cljs number)
  (->graphql [this] (str this))
  (<-graphql [this] this)
  #?@(:clj [java.lang.Integer (->graphql [this] (str this)) (<-graphql [this] this)])
  #?@(:clj [java.lang.Float (->graphql [this] (str this)) (<-graphql [this] this)])
  #?@(:clj [java.lang.Double (->graphql [this] (str this)) (<-graphql [this] this)])
  #?@(:cljs [PersistentArrayMap (->graphql [this] (map->graphql this)) (<-graphql [this] this)]
      :bb [clojure.lang.PersistentArrayMap (->graphql [this] (map->graphql this)) (<-graphql [this] this)])
  #?(:clj clojure.lang.APersistentMap :cljs PersistentHashMap :bb clojure.lang.PersistentHashMap)
  (->graphql [this] (map->graphql this))
  (<-graphql [this] this)
  #?(:bb clojure.lang.PersistentVector :clj clojure.lang.APersistentVector :cljs PersistentVector)
  (->graphql [this] (seq->graphql this))
  (<-graphql [this] this)
  #?(:bb clojure.lang.PersistentHashSet :clj clojure.lang.APersistentSet :cljs PersistentHashSet)
  (->graphql [this] (seq->graphql this))
  (<-graphql [this] this)
  #?(:clj clojure.lang.LazySeq :cljs LazySeq)
  (->graphql [this] (seq->graphql this))
  (<-graphql [this] this)
  #?(:clj clojure.lang.Keyword :cljs Keyword)
  (->graphql [this] (clojure.string/replace (name this) #"-|\s" "_"))
  (<-graphql [this] this)
  #?(:clj clojure.lang.Symbol :cljs Symbol)
  (->graphql [this] (name this))
  (<-graphql [this] this)
  #?(:clj java.util.UUID :cljs cljs.core/UUID)
  (->graphql [this] (->graphql (str this)))
  (<-graphql [this] this)
  #?@(:cljs [js/Date (->graphql [this] (.stringify js/JSON this)) (<-graphql [this] this)])
  #?@(:clj [java.util.Date (->graphql [this] (.. this toInstant toString)) (<-graphql [this] this)])
  #?(:clj java.lang.Boolean :cljs boolean)
  (->graphql [this] (str this))
  (<-graphql [this] this)
  nil
  (->graphql [_] "null")
  (<-graphql [this] this))

(defn args->graphql
  "Convert a map of arguments to GraphQL argument syntax.
   Example: {:id 123 :name \"John\"} => \"id: 123 name: \\\"John\\\"\""
  [m]
  (when (not-empty m)
    (let [r (->graphql m)]
      (subs r 1 (dec (count r))))))

(defrecord GraphQLSelection [selection]
  GraphQLTransformProtocol
  (->graphql
    [_]
    {:pre [(map? selection)
           (not-empty selection)]}
    (let [lines (reduce-kv
                  ;; Go through selections
                  (fn [r k v]
                    ;; And for each selection conj
                      ;; if value of selection is nil than
                      ;; return original field
                    (if (nil? v)
                              ;; Otherwise map function to every alias/selections 
                      (conj r (name k))
                      (concat
                        r
                        (cond->>
                          (map
                            (fn [{:keys [selections alias args]}]
                              (when (nil? k)
                                (throw
                                  (ex-info
                                    "Can't apply selection with key 'nil'"
                                    {:key k
                                     :value v
                                     :selections selection})))
                              (str
                                  ;; if there is alias than rename original field
                                (if alias
                                  (str (clojure.core/name alias) \: (name k))
                                  (name k))
                                  ;; If arguments are present, than cat args to gragphql
                                (when (not-empty args) (str \( (args->graphql args) \)))
                                  ;; and finally if selections are not empty
                                  ;; recur with indent
                                (when (not-empty selections)
                                  (if *with-indent*
                                    (f " {\n%s\n%s}"
                                       (binding [*level* (inc *level*)]
                                         (->graphql (GraphQLSelection. selections)))
                                       (generate-indent *level*))
                                    (f "{%s}" (->graphql (GraphQLSelection. selections)))))))
                            v)))))
                  []
                  selection)]
      (if *with-indent*
        (indent-lines *level* lines)
        (clojure.string/join " " lines))))
  (<-graphql [this] this))

(defrecord GraphQLQuery [name alias selection args]
  GraphQLTransformProtocol
  (->graphql
    [_]
    (assert (some? name) "Query name not provided")
    (let [name' (when name
                  (if alias
                    (str (clojure.core/name alias) \: (clojure.core/name name))
                    (clojure.core/name name)))
          args' (if (not-empty args)
                  (str \( (args->graphql args) \))
                  "")]
      (if *with-indent*
        (str
          (generate-indent (inc *level*)) name'
          args'
          (when (not-empty selection)
            (str
              \space \{ \newline
              (binding [*level* (+ *level* 2)]
                (->graphql (->GraphQLSelection selection)))
              \newline (generate-indent (inc *level*)) \} \newline)))
        (f "%s %s{%s}"
           name'
           args'
           (when (not-empty selection) (->graphql (->GraphQLSelection selection)))))))
  (<-graphql [this] this))

(defrecord GraphQLMutation [name alias args selection]
  GraphQLTransformProtocol
  (->graphql
    [_]
    (assert (some? name) "Mutation name not provided")
    (let [name' (when name
                  (if alias
                    (str (clojure.core/name alias) \: (clojure.core/name name))
                    (clojure.core/name name)))
          args' (if args
                  (str \( (args->graphql args) \))
                  "")]
      (if *with-indent*
        (str (generate-indent (inc *level*)) name' args'
             (when (not-empty selection)
               (str \space \{ \newline
                    (binding [*level* (+ *level* 2)]
                      (->graphql (->GraphQLSelection selection)))
                    \newline (generate-indent (inc *level*)) \} \newline)))
        (f "mutation {%s%s{%s}}"
           name'
           args'
           (->graphql (->GraphQLSelection selection))))))
  (<-graphql [this] this))

(defrecord GraphQLSubscription [name selection args]
  GraphQLTransformProtocol
  (->graphql
    [_]
    {:pre [(some? name)]}
    (let [args' (when args (str \( (args->graphql args) \)))
          selection' (->graphql (->GraphQLSelection selection))]
      (if *with-indent*
        (indent
          *level*
          (if (not-empty selection)
            (str "subscription {\n"
                 (indent (inc *level*) (str (clojure.core/name name) args' \space \{)) \newline
                 (indent
                   (+ 2 *level*)
                   (binding [*level* (inc *level*)]
                     selection'))
                 \newline
                 (indent (inc *level*) (str \})) \newline
                 \})
            (str "subscription {\n"
                 (indent (inc *level*) (str (clojure.core/name name) args'))
                 \newline \})))
        (f "subscription {%s%s%s}"
           (clojure.core/name name)
           (or args' "")
           (if (not-empty selection) (str \{ selection' \}) "")))))
  (<-graphql [this] this))

(defrecord GraphQLPayload [query operation variables])

(defn wrap-queries
  "Wrap multiple queries in a query block."
  [& queries]
  (str \{ \newline (clojure.string/join "" queries) \}))

(defn wrap-mutations
  "Wrap multiple mutations in a mutation block with variable bindings."
  [& mutations]
  (if (not-empty *variable-bindings*)
    (letfn [(print-binding [[a b]]
              (str "$" (name a) ":" (if (vector? b) [(symbol (name (first b)))] (name b))))]
      (str "mutation("
           (clojure.string/join " " (map print-binding (partition 2 *variable-bindings*)))
           "){\n"
           (clojure.string/join "" mutations) \}))
    (str "mutation {\n" (clojure.string/join "" mutations) \})))

(defn gen-mutation
  "Generate a mutation with variable mapping and type declarations.
   
   Input:
     {:mutation :createUser
      :variables {:user {:name \"John\"}}
      :types {:user :UserInput}
      :selection {:euuid nil :name nil}
      :alias :newUser
      :args {:force true}}
   
   Returns:
     [mutation-string type-bindings variable-mapping]"
  [{:keys [mutation variables types selection alias args]}]
  (let [variable-mapping (reduce-kv
                           (fn [r k _]
                             (assoc r k (gensym "var__")))
                           nil
                           variables)
        type-mapping (reduce-kv
                       (fn [r k v]
                         (if-let [t (get types k)]
                           (let [t' (name t)]
                             (conj r v
                                   (if-not (sequential? (get variables k)) t'
                                           (str \[ t' \]))))
                           (throw
                             (ex-info "Couldn't get variable type"
                                      {:variable v
                                       :types types}))))
                       []
                       variable-mapping)
        mutation (->graphql
                   (->GraphQLMutation
                     mutation alias
                     (reduce-kv
                       (fn [r k v]
                         (assoc r k (keyword (str \$ v))))
                       (merge variable-mapping args)
                       variable-mapping)
                     selection))]
    [mutation type-mapping (clojure.set/rename-keys variables variable-mapping)]))

(defn queries
  "Build GraphQL queries from Clojure data structures.
   
   Example:
     (queries
       [{:query :searchUser
         :alias \"users\"
         :args {:limit 10}
         :selection {:euuid nil
                     :name nil
                     :groups [{:selections {:name nil}}]}}])"
  [queries]
  (apply
    wrap-queries
    (map
      (fn [{query-name :query
            selection :selection
            alias :alias
            args :args}]
        (let [query-name (name query-name)]
          (->graphql
            (->GraphQLQuery
              query-name alias selection args))))
      queries)))

(defn mutations
  "Build GraphQL mutations from Clojure data structures.
   
   Returns a map with :query and :variables keys for execution.
   
   Example:
     (mutations
       [{:mutation :createUser
         :variables {:user {:name \"Jane\"}}
         :types {:user :UserInput}
         :selection {:euuid nil :name nil}}])"
  [mutations]
  (as-> nil data
    (reduce
      (fn [[mutations declarations variables] mutation-map]
        (let [[mutation mutation-declarations mutation-variables] (gen-mutation mutation-map)]
          [(conj mutations mutation)
           (into declarations mutation-declarations)
           (merge variables mutation-variables)]))
      [[] [] nil]
      mutations)
    (let [[mutations declarations variables] data]
      (binding [*variable-bindings* declarations]
        {:query (apply
                  wrap-mutations
                  mutations)
         :variables variables}))))

(comment
  ;; Example: Single mutation
  (gen-mutation
    {:mutation :syncUserList
     :variables {:user [{:name "jozo"}
                        {:name "tit"}
                        {:name "vrit"}]}
     :types {:user :UserInput}
     :selection {:name nil}})

  ;; Example: Multiple mutations with aliases
  (let [{:keys [query variables]} (mutations
                                    [{:mutation :syncUserList
                                      :alias :users
                                      :variables {:user [{:name "jozo"}
                                                         {:name "tit"}
                                                         {:name "vrit"}]}
                                      :types {:user :UserInput}
                                      :selection {:name nil}}
                                     {:mutation :syncUserGroup
                                      :alias :groups
                                      :variables {:user_group {:name "TestGroup"}}
                                      :types {:user_group :UserGroupInput}
                                      :selection {:euuid nil
                                                  :name nil
                                                  :users [{:alias :dorks
                                                           :selections
                                                           {:euuid nil
                                                            :name nil}}]}}
                                     {:mutation "Toggle_something"
                                      :alias :active}])]
    (println query)
    (clojure.pprint/pprint variables))

  ;; Example: Query with nested selections
  (time
    (println
      (queries
        [{:query :searchUser
          :alias "users"
          :selection {:euuid nil
                      :name nil
                      :groups [{:selections
                                {:euuid nil
                                 :name nil}}]
                      :roles [{:selections
                               {:euuid nil
                                :name nil}}]}}]))))
