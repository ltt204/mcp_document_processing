# Worker Pool Second edition

In this, I have move the parsing to another process - a worker. 
Each worker can only proceed one job - this is because the phylosophy about "When the worker die, only the job is being processed die". So Im not allow the worker to queue any job. To parallelly process jobs, I will spin multiple process for it. 

## gRPC
gRPC is built on top of protobuf: protobuf tell us to define the contract or schema in the `.proto` file, and that schema provide a way to serialize object into the very efficient binary representation 

![alt text](image.png)

gRPC provides built-in tools like Deadline or Streaming. With this project I use mostly Unary method so the Deadline is the most valuable for me. 

Also, the contract in `.proto` file which helps generating code for both worker and client. Two side following the contract and a small mismatch when passing argument can be detect at compile time. 

## The problem
When working with gRPC, the mindset about synchronous request/response when working with REST is still there. 

I mentioned about built-in tool - Deadline - which set a deadline for a worker, after a period of time, the job is cancelled. Client wont wait for it - Worker stop process it. 

My thoughts was like: When the worker received the cancellation signal, it will response to the client. And when client received the response (the error one with status code is DEADLINE_EXCEEDED), it then send the job waiting in the queue. But not.

P/S: Just for the DEADLINE_EXCEEDED or CANCELLED. Because these can be detected from client side so it can proactively throw the exception right away. For other like INVALID_ARGUMENT, or RESOURCE_EXHAUSTED, those are detected on server side so the client deffinitely need to wait for he error information.

```java
public String convert(ParsingRequest request, long duration, TimeUnit timeUnit) throws StatusRuntimeException {
    ParsingResult response = blockingStub
            .withDeadlineAfter(duration, timeUnit)
            .convert(request);

    return response.getContent();
}
```
These line of code is from `McpClient.java`. When the deadline is exceeded, it immediately throws the exception and not waiting for the worker to response. 

The worker log should be like this:
```sh
PDFParsingService: Parsing page 655 of 20000
PDFParsingService: Parsing page 656 of 20000
Client cancelled the request for job 32746e2c-d51a-4133-bf28-20d534f5c9a0 # --> cancellation signals
# --> Receive the Signal but can only set the interrupted flag to true, the thread can only be stopped by itself

Job f6af1a82-e6c1-4727-91bf-c9646b7a8a4c was rejected: ... .ThreadPoolExecutor@17d919b6[Running, pool size = 1, active threads = 1, queued tasks = 0, completed tasks = 0] # --> The next job is comming up, but the thread is not freed --> reject jobs. 

PDFParsingService: Parsing page 657 of 20000
PDFParsingService: Thread was interrupted during parsing.
```

As I said, the deadline is only signal the worker, and then immediately throw exception. Both worker and client have different ideas about failed job. This bring me to retry mechanism

## Retry mechanisms, backoff strategies, and jitter.
The article I used to implement, easy to follow and understand btw: [Mastering Expotential Backoff in Distributed System](https://betterstack.com/community/guides/monitoring/exponential-backoff/#implementing-exponential-backoff)

There are max retries time and the list of Status Code that I allowed the Client to retry. The way for calculating delay time is detailly described in the article. Im not gonna repeat it here. 

## So far so good. 
That's really much of it. There is a long way to work on this and I will update the doc with worker pool 3 4 and soon.