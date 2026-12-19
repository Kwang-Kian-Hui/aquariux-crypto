# Assumptions
1. i have rounded the total amount to 8 decimals place using half up rounding. 
2. since there are no orderbooks I am assuming every trade is filled completely at the current market price

# Fixes
1. ask and bid prices was swapped in the PriceUpdateScheduler
2. getCryptoPairId() returned the wrong id because the true false logic was swapped
3. i realised that the scheduled call wasn't getting executed, so I added @EnableScheduling in SchedulerConfig