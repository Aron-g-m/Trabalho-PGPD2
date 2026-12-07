`TESTES COMPLETOS`

`C:\Users\User\Desktop\1>java --enable-native-access=ALL-UNNAMED Test`

`N               | Threads | Mode             | Execution Time (ms) | Valid | Speedup  | Efficiency | Parallelizability`  
`-----------------------------------------------------------------------------------------------------------------`  
`1000000000      | 1       | Concurrent       | 3124.25             | YES   | 1.00     | 1.00       | 1.00`  
`1000000000      | 1       | Parallel         | 3409.86             | YES   | 0.92     | 0.92       | 1.00`  
`1000000000      | 1       | ParallelAffinity | 3714.90             | YES   | 0.84     | 0.84       | 1.00`  
`1000000000      | 2       | Concurrent       | 1660.86             | YES   | 1.00     | 0.50       | 1.00`  
`1000000000      | 2       | Parallel         | 1774.71             | YES   | 0.94     | 0.47       | 1.00`  
`1000000000      | 2       | ParallelAffinity | 2800.66             | YES   | 0.59     | 0.30       | 1.00`  
`1000000000      | 3       | Concurrent       | 1484.00             | YES   | 1.00     | 0.33       | 1.00`  
`1000000000      | 3       | Parallel         | 1447.78             | YES   | 1.03     | 0.34       | 0.96`  
`1000000000      | 3       | ParallelAffinity | 1713.48             | YES   | 0.87     | 0.29       | 1.00`  
`1000000000      | 4       | Concurrent       | 1292.61             | YES   | 1.00     | 0.25       | 1.00`  
`1000000000      | 4       | Parallel         | 1334.22             | YES   | 0.97     | 0.24       | 1.00`  
`1000000000      | 4       | ParallelAffinity | 1332.90             | YES   | 0.97     | 0.24       | 1.00`  
`1000000000      | 4       | Distributed      | 3484.58             | YES   | 0.37     | 0.09       | 1.00`  
`5000000000      | 1       | Concurrent       | 15479.73            | YES   | 1.00     | 1.00       | 1.00`  
`5000000000      | 1       | Parallel         | 16380.98            | YES   | 0.94     | 0.94       | 1.00`  
`5000000000      | 1       | ParallelAffinity | 16808.12            | YES   | 0.92     | 0.92       | 1.00`  
`5000000000      | 2       | Concurrent       | 8476.19             | YES   | 1.00     | 0.50       | 1.00`  
`5000000000      | 2       | Parallel         | 9071.38             | YES   | 0.93     | 0.47       | 1.00`  
`5000000000      | 2       | ParallelAffinity | 13830.28            | YES   | 0.61     | 0.31       | 1.00`  
`5000000000      | 3       | Concurrent       | 7758.25             | YES   | 1.00     | 0.33       | 1.00`  
`5000000000      | 3       | Parallel         | 7608.69             | YES   | 1.02     | 0.34       | 0.97`  
`5000000000      | 3       | ParallelAffinity | 7807.98             | YES   | 0.99     | 0.33       | 1.00`  
`5000000000      | 4       | Concurrent       | 6943.00             | YES   | 1.00     | 0.25       | 1.00`  
`5000000000      | 4       | Parallel         | 7382.28             | YES   | 0.94     | 0.24       | 1.00`  
`5000000000      | 4       | ParallelAffinity | 7198.94             | YES   | 0.96     | 0.24       | 1.00`  
`5000000000      | 4       | Distributed      | 9692.84             | YES   | 0.72     | 0.18       | 1.00`  
`10000000000     | 1       | Concurrent       | 31649.43            | YES   | 1.00     | 1.00       | 1.00`  
`10000000000     | 1       | Parallel         | 32352.80            | YES   | 0.98     | 0.98       | 1.00`  
`10000000000     | 1       | ParallelAffinity | 33139.03            | YES   | 0.96     | 0.96       | 1.00`  
`10000000000     | 2       | Concurrent       | 16885.71            | YES   | 1.00     | 0.50       | 1.00`  
`10000000000     | 2       | Parallel         | 17912.94            | YES   | 0.94     | 0.47       | 1.00`  
`10000000000     | 2       | ParallelAffinity | 28203.06            | YES   | 0.60     | 0.30       | 1.00`  
`10000000000     | 3       | Concurrent       | 15543.16            | YES   | 1.00     | 0.33       | 1.00`  
`10000000000     | 3       | Parallel         | 16233.87            | YES   | 0.96     | 0.32       | 1.00`  
`10000000000     | 3       | ParallelAffinity | 15597.21            | YES   | 1.00     | 0.33       | 1.00`  
`10000000000     | 4       | Concurrent       | 14324.23            | YES   | 1.00     | 0.25       | 1.00`  
`10000000000     | 4       | Parallel         | 14510.64            | YES   | 0.99     | 0.25       | 1.00`  
`10000000000     | 4       | ParallelAffinity | 14600.49            | YES   | 0.98     | 0.25       | 1.00`  
`10000000000     | 4       | Distributed      | 20035.48            | YES   | 0.71     | 0.18       | 1.00`

`TestQuick (VERSÃO REDUZIDA)`

`C:\Users\User\Desktop\1>java --enable-native-access=ALL-UNNAMED TestQuick`

`N               | Threads | Mode             | Execution Time (ms) | Valid | Speedup  | Efficiency | Parallelizability`  
`-----------------------------------------------------------------------------------------------------------------`  
`1000            | 1       | Concurrent       | 11.61               | YES   | 1.00     | 1.00       | 1.00`  
`1000            | 1       | Parallel         | 4.72                | YES   | 2.46     | 2.46       | 1.00`  
`1000            | 1       | ParallelAffinity | 278.93              | YES   | 0.04     | 0.04       | 1.00`  
`1000            | 2       | Concurrent       | 1.38                | YES   | 1.00     | 0.50       | 1.00`  
`1000            | 2       | Parallel         | 1.22                | YES   | 1.13     | 0.57       | 0.77`  
`1000            | 2       | ParallelAffinity | 1.50                | YES   | 0.93     | 0.46       | 1.00`  
`1000            | 3       | Concurrent       | 1.37                | YES   | 1.00     | 0.33       | 1.00`  
`1000            | 3       | Parallel         | 1.32                | YES   | 1.04     | 0.35       | 0.95`  
`1000            | 3       | ParallelAffinity | 1.40                | YES   | 0.98     | 0.33       | 1.00`  
`1000            | 4       | Concurrent       | 1.73                | YES   | 1.00     | 0.25       | 1.00`  
`1000            | 4       | Parallel         | 1.58                | YES   | 1.10     | 0.27       | 0.88`  
`1000            | 4       | ParallelAffinity | 2.23                | YES   | 0.78     | 0.19       | 1.00`  
`1000            | 4       | Distributed      | 1122.60             | YES   | 0.00     | 0.00       | 1.00`  
`5000            | 1       | Concurrent       | 1.85                | YES   | 1.00     | 1.00       | 1.00`  
`5000            | 1       | Parallel         | 2.01                | YES   | 0.92     | 0.92       | 1.00`  
`5000            | 1       | ParallelAffinity | 3.67                | YES   | 0.50     | 0.50       | 1.00`  
`5000            | 2       | Concurrent       | 1.74                | YES   | 1.00     | 0.50       | 1.00`  
`5000            | 2       | Parallel         | 2.85                | YES   | 0.61     | 0.30       | 1.00`  
`5000            | 2       | ParallelAffinity | 2.59                | YES   | 0.67     | 0.34       | 1.00`  
`5000            | 3       | Concurrent       | 2.00                | YES   | 1.00     | 0.33       | 1.00`  
`5000            | 3       | Parallel         | 7.43                | YES   | 0.27     | 0.09       | 1.00`  
`5000            | 3       | ParallelAffinity | 4.27                | YES   | 0.47     | 0.16       | 1.00`  
`5000            | 4       | Concurrent       | 1.85                | YES   | 1.00     | 0.25       | 1.00`  
`5000            | 4       | Parallel         | 3.02                | YES   | 0.61     | 0.15       | 1.00`  
`5000            | 4       | ParallelAffinity | 3.73                | YES   | 0.49     | 0.12       | 1.00`  
`5000            | 4       | Distributed      | 1405.18             | YES   | 0.00     | 0.00       | 1.00`  
`10000           | 1       | Concurrent       | 2.62                | YES   | 1.00     | 1.00       | 1.00`  
`10000           | 1       | Parallel         | 4.61                | YES   | 0.57     | 0.57       | 1.00`  
`10000           | 1       | ParallelAffinity | 5.12                | YES   | 0.51     | 0.51       | 1.00`  
`10000           | 2       | Concurrent       | 3.19                | YES   | 1.00     | 0.50       | 1.00`  
`10000           | 2       | Parallel         | 5.46                | YES   | 0.58     | 0.29       | 1.00`  
`10000           | 2       | ParallelAffinity | 6.76                | YES   | 0.47     | 0.24       | 1.00`  
`10000           | 3       | Concurrent       | 3.17                | YES   | 1.00     | 0.33       | 1.00`  
`10000           | 3       | Parallel         | 5.68                | YES   | 0.56     | 0.19       | 1.00`  
`10000           | 3       | ParallelAffinity | 4.58                | YES   | 0.69     | 0.23       | 1.00`  
`10000           | 4       | Concurrent       | 2.40                | YES   | 1.00     | 0.25       | 1.00`  
`10000           | 4       | Parallel         | 4.09                | YES   | 0.59     | 0.15       | 1.00`  
`10000           | 4       | ParallelAffinity | 3.83                | YES   | 0.63     | 0.16       | 1.00`  
`10000           | 4       | Distributed      | 981.83              | YES   | 0.00     | 0.00       | 1.00`

`C:\Users\User\Desktop\1>`

